package com.geist.commandcenter.ui

import android.accounts.Account
import android.accounts.AccountManager
import android.accounts.OperationCanceledException
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geist.commandcenter.BuildConfig
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.ClinicGeoRadar
import com.geist.commandcenter.data.ClinicPlaybookEntity
import com.geist.commandcenter.data.CommissionerLogEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CouncilEventEntity
import com.geist.commandcenter.data.CredentialEntity
import com.geist.commandcenter.data.DowntimeGameEntity
import com.geist.commandcenter.data.FamilyItemEntity
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.GoogleAccountEntity
import com.geist.commandcenter.data.JournalEntryEntity
import com.geist.commandcenter.data.MbSessionEntity
import com.geist.commandcenter.data.MeritBadgeEntity
import com.geist.commandcenter.data.NearbyClinicMatch
import com.geist.commandcenter.data.PhillyTeamEntity
import com.geist.commandcenter.data.ScoutProgressEntity
import com.geist.commandcenter.data.SeedData
import com.geist.commandcenter.data.ServiceLogEntity
import com.geist.commandcenter.data.SettingEntity
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.VehicleEntity
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.autopilot.AutopilotEngine
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.network.AppUpdater
import com.geist.commandcenter.network.CommuteWeatherClient
import com.geist.commandcenter.network.CommuteWeatherReport
import com.geist.commandcenter.network.GmailMessageSummary
import com.geist.commandcenter.network.GoogleDeviceBridge
import com.geist.commandcenter.network.GoogleTaskSummary
import com.geist.commandcenter.network.GoogleWorkspaceRestClient
import com.geist.commandcenter.network.PhillyLiveSync
import com.geist.commandcenter.network.PixelGoogleCalendar
import com.geist.commandcenter.network.ReleaseUpdateInfo
import com.geist.commandcenter.network.UnifiedGoogleEvent
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

data class GeistUiState(
    val isReady: Boolean = false,
    val settings: Map<String, String> = emptyMap(),
    val meritBadges: List<MeritBadgeEntity> = emptyList(),
    val scoutProgress: List<ScoutProgressEntity> = emptyList(),
    val mbSessions: List<MbSessionEntity> = emptyList(),
    val councilEvents: List<CouncilEventEntity> = emptyList(),
    val clinics: List<ClinicEntity> = emptyList(),
    val shifts: List<ShiftEntity> = emptyList(),
    val vehicles: List<VehicleEntity> = emptyList(),
    val serviceLogs: List<ServiceLogEntity> = emptyList(),
    val familyItems: List<FamilyItemEntity> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val downtimeGames: List<DowntimeGameEntity> = emptyList(),
    val phillyTeams: List<PhillyTeamEntity> = emptyList(),
    val googleAccounts: List<GoogleAccountEntity> = emptyList(),
    val timeEntries: List<TimeEntryEntity> = emptyList(),
    val clinicPlaybooks: List<ClinicPlaybookEntity> = emptyList(),
    val credentials: List<CredentialEntity> = emptyList(),
    val commissionerLogs: List<CommissionerLogEntity> = emptyList(),
)

data class GoogleHubUiState(
    val syncing: Boolean = false,
    val pixelCalendars: List<PixelGoogleCalendar> = emptyList(),
    val unifiedEvents: List<UnifiedGoogleEvent> = emptyList(),
    val googleTasks: List<GoogleTaskSummary> = emptyList(),
    val gmailMessages: List<GmailMessageSummary> = emptyList(),
    val statusMessage: String = "Ready to connect your Pixel Google accounts",
)

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Int = 0,
    val latestInfo: ReleaseUpdateInfo? = null,
    val statusMessage: String = "",
)

data class PhillySyncUiState(
    val syncing: Boolean = false,
    val statusText: String = "Offline cache ready",
)

data class WatchCompanionUiState(
    val connectedNodes: List<com.geist.commandcenter.wear.ConnectedWatchNode> = emptyList(),
    val syncing: Boolean = false,
    val downloadingWatchApk: Boolean = false,
    val downloadProgress: Int = 0,
    val lastSyncMessage: String = "Auto-sync active for Pixel Watch 4",
)

sealed class BookingResult {
    data class Success(val message: String) : BookingResult()
    data class Blocked(val title: String, val reason: String) : BookingResult()
    data class Error(val message: String) : BookingResult()
}

class GeistViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = GeistDatabase.getInstance(application).dao()
    private val seeded = MutableStateFlow(false)

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _phillySyncState = MutableStateFlow(PhillySyncUiState())
    val phillySyncState: StateFlow<PhillySyncUiState> = _phillySyncState.asStateFlow()

    private val _watchState = MutableStateFlow(WatchCompanionUiState())
    val watchState: StateFlow<WatchCompanionUiState> = _watchState.asStateFlow()

    private val _googleHubState = MutableStateFlow(GoogleHubUiState())
    val googleHubState: StateFlow<GoogleHubUiState> = _phillyOrGoogleHubFlow()

    private val _requestedTab = MutableStateFlow<String?>(null)
    val requestedTab: StateFlow<String?> = _requestedTab.asStateFlow()

    private val _requestedWave2Sheet = MutableStateFlow<String?>(null)
    val requestedWave2Sheet: StateFlow<String?> = _requestedWave2Sheet.asStateFlow()

    private val _weatherReport = MutableStateFlow<CommuteWeatherReport?>(null)
    val weatherReport: StateFlow<CommuteWeatherReport?> = _weatherReport.asStateFlow()

    private val _nearbyClinic = MutableStateFlow<NearbyClinicMatch?>(null)
    val nearbyClinic: StateFlow<NearbyClinicMatch?> = _nearbyClinic.asStateFlow()

    private val _undoMessage = MutableStateFlow<String?>(null)
    val undoMessage: StateFlow<String?> = _undoMessage.asStateFlow()
    private var pendingUndoAction: (suspend () -> Unit)? = null
    private var undoTimerJob: Job? = null

    private val _incomingShareDraft = MutableStateFlow<com.geist.commandcenter.data.IncomingShareDraft?>(null)
    val incomingShareDraft: StateFlow<com.geist.commandcenter.data.IncomingShareDraft?> = _incomingShareDraft.asStateFlow()

    private fun _phillyOrGoogleHubFlow(): StateFlow<GoogleHubUiState> = _googleHubState.asStateFlow()

    fun requestNavigateTab(tabName: String) {
        _requestedTab.value = tabName.uppercase()
    }

    fun consumeRequestedTab() {
        _requestedTab.value = null
    }

    fun requestOpenWave2Sheet(sheetId: String) {
        _requestedWave2Sheet.value = sheetId
    }

    fun consumeWave2Sheet() {
        _requestedWave2Sheet.value = null
    }

    fun handleQuickPunchShortcut() {
        viewModelScope.launch(Dispatchers.IO) {
            val active = dao.getActiveTimeEntry()
            if (active != null && active.isActive) {
                clockOut(active.id, alsoApplyClinicMileage = true)
            } else {
                val todayIso = LocalDate.now().toString()
                val todayShift = dao.observeShifts().first().firstOrNull { it.dateIso == todayIso }
                val targetClinic = todayShift?.clinicId ?: "exeter"
                clockIn(targetClinic, "Clocked in via Pixel App Shortcut")
            }
            _requestedTab.value = "CLOCK"
        }
    }

    companion object {
        const val DEFAULT_GOOGLE_ACCOUNT_EMAIL = "Geisty3@gmail.com"
    }

    private var lastHandledOAuthCode: String? = null
    private var autoDriveBackupJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            SeedData.populateIfEmpty(dao)
            // Always upsert full clinic directory & default credential templates for upgrading installs
            dao.insertClinics(SeedData.clinics())
            dao.insertCredentialsIgnore(SeedData.defaultCredentials())
            // v6.5.1: Seamlessly upgrade existing College Football 26 / Madden 26 titles to 27 while preserving team, season, record & notes
            dao.observeDowntimeGames().first().forEach { g ->
                val upgradedTitle = when {
                    g.id == "cfb26" && g.title != "College Football 27" -> "College Football 27"
                    g.id == "madden26" && g.title != "Madden 27" -> "Madden 27"
                    else -> null
                }
                if (upgradedTitle != null) {
                    dao.upsertDowntimeGame(g.copy(title = upgradedTitle))
                }
            }
            val bootSettings = dao.observeSettings().first().associate { it.key to it.value }
            if (bootSettings["googleOAuthClientId"].isNullOrBlank()) {
                dao.upsertSetting(
                    SettingEntity(
                        "googleOAuthClientId",
                        GoogleWorkspaceRestClient.DEFAULT_ANDROID_CLIENT_ID,
                    )
                )
            }
            if (bootSettings["onlyOwnedCalendars"].isNullOrBlank() || bootSettings["showAllCalendars_v192"] != "true") {
                dao.upsertSetting(SettingEntity("onlyOwnedCalendars", "false"))
                dao.upsertSetting(SettingEntity("showAllCalendars_v192", "true"))
            }
            if (bootSettings["defaultGoogleAccountEmail"].isNullOrBlank()) {
                dao.upsertSetting(SettingEntity("defaultGoogleAccountEmail", DEFAULT_GOOGLE_ACCOUNT_EMAIL))
            }
            if (bootSettings["purgedDemoUnknownNames_v180"] != "true") {
                purgeUnknownSampleRecordsInternal(getApplication())
                dao.getAllGoogleAccounts()
                    .filter { it.source == "pixel" }
                    .forEach { dao.deleteGoogleAccount(it.email) }
                dao.upsertSetting(SettingEntity("purgedDemoUnknownNames_v180", "true"))
            }
            if (bootSettings["reimbV3CutoverDone"] != "true") {
                val preExistingIds = dao.observeShifts().first().map { it.id }.toSet()
                dao.upsertSetting(
                    SettingEntity(
                        "reimbLegacyPreV3IdsPipe",
                        com.geist.commandcenter.data.ReimbursementLedgerEngine.encodePipeIds(preExistingIds),
                    )
                )
                if (bootSettings["reimbStartDateIso"].isNullOrBlank()) {
                    dao.upsertSetting(
                        SettingEntity(
                            "reimbStartDateIso",
                            com.geist.commandcenter.data.ReimbursementLedgerEngine.DEFAULT_CUTOVER_DATE_ISO,
                        )
                    )
                }
                if (bootSettings["reimbAutoMode"].isNullOrBlank()) {
                    dao.upsertSetting(
                        SettingEntity(
                            "reimbAutoMode",
                            com.geist.commandcenter.data.ReimbursementLedgerEngine.MODE_AUTO_FROM_HERE,
                        )
                    )
                }
                dao.upsertSetting(SettingEntity("reimbV3CutoverDone", "true"))
            }
            if (bootSettings["cleanSlateManualFirst_v310"] != "true") {
                // 1. Lock outbound Google Calendar push & Autopilot auto-creation OFF by default
                dao.upsertSetting(SettingEntity("autoSyncToGoogleCalendar", "false"))
                dao.upsertSetting(SettingEntity("autopilotImportEnabled", "false"))
                dao.upsertSetting(SettingEntity("autopilotMileageEnabled", "false"))
                dao.upsertSetting(SettingEntity("autopilotRoutinesEnabled", "false"))

                // 2. Remove synthetic Autopilot / pre-seeded items not created manually by user
                dao.observeShifts().first().forEach { s ->
                    if (s.notes.contains("Auto-imported from Google Calendar", ignoreCase = true) ||
                        s.notes.contains("Auto-detected from Gmail", ignoreCase = true)
                    ) {
                        dao.deleteShift(s.id)
                    }
                }
                dao.observeMbSessions().first().forEach { m ->
                    if (m.notes.contains("Auto-imported from Google Calendar", ignoreCase = true)) {
                        dao.deleteMbSession(m.id)
                    }
                }
                dao.observeCouncilEvents().first().forEach { c ->
                    if (c.id == "ce-1" ||
                        c.id.startsWith("auto-rt-") ||
                        c.notes.contains("Auto-imported from Google Calendar", ignoreCase = true) ||
                        c.notes.contains("Auto-scheduled", ignoreCase = true)
                    ) {
                        dao.deleteCouncilEvent(c.id)
                    }
                }
                dao.observeFamilyItems().first().forEach { f ->
                    if (f.id.startsWith("auto-danny-") ||
                        f.subtag == "Auto-Routine" ||
                        f.notes.contains("Auto-imported from Google Calendar", ignoreCase = true)
                    ) {
                        dao.deleteFamilyItem(f.id)
                    }
                }

                // 3. Reset artificial starter Kia Soul odometers (38,420 / 94,150) to 0 if user hasn't logged a real service entry
                val sLogs = dao.observeServiceLogs().first()
                dao.observeVehicles().first().forEach { v ->
                    val hasUserService = sLogs.any { it.vehicleId == v.id }
                    val isSeed2023 = v.id == "kia-2023" && v.lastOilOdometer == 34800 && v.lastTireOdometer == 33500
                    val isSeed2016 = v.id == "kia-2016" && v.lastOilOdometer == 90200 && v.lastTireOdometer == 88000
                    if (!hasUserService && (isSeed2023 || isSeed2016)) {
                        dao.updateVehicle(
                            v.copy(
                                odometer = 0,
                                lastOilOdometer = 0,
                                lastTireOdometer = 0,
                                inspectionDue = "",
                            )
                        )
                    }
                }

                // 4. Clear pre-seeded 6-days-ago Danny placeholder if untouched
                if (bootSettings["dannyNotes"]?.startsWith("Catch up with Danny in South Carolina") == true) {
                    dao.upsertSetting(SettingEntity("dannyLastContact", ""))
                    dao.upsertSetting(SettingEntity("dannyNotes", ""))
                }

                dao.upsertSetting(SettingEntity("cleanSlateManualFirst_v310", "true"))
                purgeAllGeistEventsFromGoogleCalendarsInternal(getApplication())
            }
            if (bootSettings["ratesLocked_v311"] != "true") {
                dao.upsertSetting(SettingEntity("ccmaHourlyRateUsd", "21.96"))
                dao.upsertSetting(SettingEntity("hourlyPayRate", "21.96"))
                dao.upsertSetting(SettingEntity("reimbRatePerMile", "0.76"))
                dao.upsertSetting(SettingEntity("ratesLocked_v311", "true"))
            }
            if (bootSettings["purgedOutOfPurviewCouncil_v611"] != "true") {
                dao.observeCouncilEvents().first().forEach { c ->
                    if (!com.geist.commandcenter.data.CalendarPurviewFilter.isCouncilEventInPurview(c)) {
                        dao.deleteCouncilEvent(c.id)
                    }
                }
                dao.upsertSetting(SettingEntity("purgedOutOfPurviewCouncil_v611", "true"))
            }
            if (bootSettings["kia2023ComplianceSeeded_v550"] != "true") {
                dao.getVehicleById("kia-2023")?.let { kia23 ->
                    if (kia23.inspectionDue.isBlank()) {
                        dao.updateVehicle(kia23.copy(inspectionDue = "2027-10"))
                    }
                }
                val existingComp = com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine
                    .parseConfigs(bootSettings[com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.SETTINGS_KEY])
                    .toMutableMap()
                val prev23 = existingComp["kia-2023"]
                existingComp["kia-2023"] = com.geist.commandcenter.data.KiaComplianceConfig(
                    vehicleId = "kia-2023",
                    inspectionDueYm = "2027-10",
                    registrationDueYm = "2027-09",
                    estimatedWeeklyMiles = prev23?.estimatedWeeklyMiles ?: 310,
                    regValidFromIso = "2026-10-09",
                    regExpiresIso = "2027-09-30",
                    insuranceCarrierCycle = "State Farm (Monthly)",
                    insuranceEffectiveIso = "2026-08-28",
                    insuranceSixMonthExpiresIso = "2027-02-28",
                    nextGreaseOilDueDateIso = prev23?.nextGreaseOilDueDateIso.orEmpty(),
                )
                dao.upsertSetting(
                    SettingEntity(
                        com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.SETTINGS_KEY,
                        com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.encodeConfigs(existingComp),
                    )
                )
                val gbKey = com.geist.commandcenter.data.KiaGloveboxAndFuelEngine.gloveboxKeyFor("kia-2023")
                val curGb = com.geist.commandcenter.data.KiaGloveboxAndFuelEngine.parseGlovebox(bootSettings[gbKey], "kia-2023")
                val nextGb = curGb.copy(
                    registrationDueIso = curGb.registrationDueIso.ifBlank { "2027-09-30 (Valid from 2026-10-09)" },
                    insuranceNote = curGb.insuranceNote.ifBlank { "State Farm · Monthly · 6-Mo Policy 8/28/2026 – 2/28/2027" },
                )
                dao.upsertSetting(SettingEntity(gbKey, com.geist.commandcenter.data.KiaGloveboxAndFuelEngine.encodeGlovebox(nextGb)))
                dao.upsertSetting(SettingEntity("kia2023ComplianceSeeded_v550", "true"))
            }
            if (bootSettings["seededDefaultGeisty3_v191"] != "true") {
                val existingAccs = dao.getAllGoogleAccounts()
                if (existingAccs.none { it.email.equals(DEFAULT_GOOGLE_ACCOUNT_EMAIL, ignoreCase = true) }) {
                    dao.upsertGoogleAccount(
                        GoogleAccountEntity(
                            email = DEFAULT_GOOGLE_ACCOUNT_EMAIL,
                            displayName = "Geisty3",
                            roleLabel = "Personal",
                            source = "pixel_linked",
                            accessToken = "",
                            refreshToken = "",
                            tokenExpiresAt = 0L,
                            syncCalendar = true,
                            syncDrive = true,
                            syncTasks = false,
                            syncGmail = true,
                            addedAt = System.currentTimeMillis(),
                        )
                    )
                }
                dao.upsertSetting(SettingEntity("seededDefaultGeisty3_v191", "true"))
            }
            seeded.value = true

            // Sync active Time Clock Lock-Screen notification & Pixel Home-Screen Widget
            val appCtx = getApplication<Application>()
            GeistNotificationScheduler.ensureChannels(appCtx)
            GeistNotificationScheduler.schedulePeriodicAutopilotJob(appCtx)
            val bootActive = dao.getActiveTimeEntry()
            val bootClinics = dao.observeClinics().first().associateBy { it.id }
            val bootLoc = if (bootActive?.clinicId == "admin") "Admin" else bootClinics[bootActive?.clinicId]?.name ?: bootActive?.clinicId.orEmpty()
            GeistNotificationScheduler.syncActiveTimeClockNotification(appCtx, bootActive, bootLoc)
            GeistCommandWidgetProvider.refreshAllWidgets(appCtx)

            // Auto-sync live Philly scoreboard & Birdsboro commute weather in background when online
            refreshPhillyScoresLive(silent = true)
            refreshCommuteWeather()

            // Sync chosen Google accounts & run Hands-Free Autopilot pass
            refreshAllGoogleServices(appCtx, silent = true)

            // Auto-check GitHub Releases on startup
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val repo = settingsMap["updateRepoSlug"].orEmpty().ifBlank {
                "geisty3-design/geist-command-center-android"
            }
            if (repo.contains("/")) {
                checkForAppUpdate(repoSlug = repo, silent = true)
            }
            startAutoWatchSyncObserver()
        }
    }

    fun runAutopilotNow(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            refreshAllGoogleServices(context, silent = false)
        }
    }

    private fun scheduleAutoDriveBackup() {
        autoDriveBackupJob?.cancel()
        autoDriveBackupJob = viewModelScope.launch(Dispatchers.IO) {
            delay(3_500L)
            val appCtx = getApplication<Application>()
            val settings = dao.observeSettings().first().associate { it.key to it.value }
            if (settings["autopilotSyncEnabled"] == "false") return@launch

            val snapshot = uiState.value
            if (!snapshot.isReady) return@launch
            val activeProfile = settings["activeFamilyProfile"].orEmpty().ifBlank { "you" }
            val isAdminDevice = activeProfile.equals("you", ignoreCase = true)
            val fullPayload = GoogleDeviceBridge.exportUniversalSyncJson(snapshot)
            val familyPayload = GoogleDeviceBridge.exportFamilySharedSyncJson(snapshot)

            // 1. Auto-save to persisted Pixel Drive SAF URI if configured (Admin device only for full vault)
            val persistedUri = settings["persistedDriveUri"].orEmpty()
            var backedUp = false
            if (isAdminDevice && persistedUri.isNotBlank()) {
                runCatching {
                    appCtx.contentResolver.openOutputStream(Uri.parse(persistedUri), "wt")?.use { out ->
                        out.write(fullPayload.toByteArray(Charsets.UTF_8))
                    }
                    backedUp = true
                }
            }

            // 2. Auto-save to OAuth Drive account (Geisty3@gmail.com preferred)
            val defaultEmail = settings["defaultGoogleAccountEmail"].orEmpty().ifBlank { DEFAULT_GOOGLE_ACCOUNT_EMAIL }
            val driveAccounts = dao.getAllGoogleAccounts()
                .filter { it.syncDrive && it.source == "oauth" && it.accessToken.isNotBlank() }
                .sortedByDescending { it.email.equals(defaultEmail, ignoreCase = true) }
            if (driveAccounts.isNotEmpty()) {
                val clientId = settings["googleOAuthClientId"].orEmpty()
                val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, driveAccounts.first(), appCtx)
                if (fresh != null) {
                    if (isAdminDevice) {
                        if (GoogleWorkspaceRestClient.uploadSyncBackupToDrive(fresh.accessToken, fullPayload).isSuccess) {
                            backedUp = true
                        }
                    }
                    if (settings["familySharedSyncEnabled"] != "false") {
                        if (GoogleWorkspaceRestClient.uploadNamedJsonToDrive(
                                fresh.accessToken,
                                GoogleWorkspaceRestClient.FAMILY_SYNC_FILENAME,
                                familyPayload,
                            ).isSuccess
                        ) {
                            backedUp = true
                        }
                    }
                    if (settings[com.geist.commandcenter.data.CoCaptainCloudRoomEngine.SETTINGS_KEY_CLOUD_AUTO_ENABLED] != "false") {
                        if (syncCoCaptainCloudRoomInternal(fresh.accessToken) != null) {
                            backedUp = true
                        }
                    }
                }
            }

            if (backedUp) {
                val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                dao.upsertSetting(SettingEntity("lastDriveSyncLabel", "Auto-saved to Google Drive at $stamp"))
            }
        }
    }

    private suspend fun tryNewPhoneAutoRestoreFromDriveInternal(email: String, accessToken: String) {
        val settings = dao.observeSettings().first().associate { it.key to it.value }
        if (settings["autoRestoredFromDriveOnce"] == "true") return
        val activeProfile = settings["activeFamilyProfile"].orEmpty().ifBlank { "you" }
        val defaultEmail = settings["defaultGoogleAccountEmail"].orEmpty().ifBlank { DEFAULT_GOOGLE_ACCOUNT_EMAIL }

        if (activeProfile.equals("you", ignoreCase = true) && email.equals(defaultEmail, ignoreCase = true)) {
            GoogleWorkspaceRestClient.downloadSyncBackupFromDrive(accessToken).onSuccess { json ->
                val count = GoogleDeviceBridge.importUniversalSyncJson(dao, json)
                dao.upsertSetting(SettingEntity("autoRestoredFromDriveOnce", "true"))
                val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                dao.upsertSetting(SettingEntity("lastDriveSyncLabel", "New-Phone Auto-Restored ($count items) at $stamp"))
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "New-Phone Auto-Restore complete: restored $count records from $email Drive!"
                )
            }
        } else if (!activeProfile.equals("you", ignoreCase = true)) {
            GoogleWorkspaceRestClient.downloadNamedJsonFromDrive(
                accessToken,
                GoogleWorkspaceRestClient.FAMILY_SYNC_FILENAME,
            ).onSuccess { json ->
                val count = GoogleDeviceBridge.importUniversalSyncJson(dao, json)
                dao.upsertSetting(SettingEntity("autoRestoredFromDriveOnce", "true"))
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "Synced $count Shared Family Hub records from $email Drive!"
                )
            }
        }
    }

    private suspend fun purgeUnknownSampleRecordsInternal(context: Context) {
        SeedData.LEGACY_DEMO_SCOUT_IDS.forEach { dao.deleteScoutProgress(it) }
        dao.observeScoutProgress().first()
            .filter { it.scoutName in SeedData.UNKNOWN_SAMPLE_NAMES }
            .forEach { dao.deleteScoutProgress(it.id) }

        SeedData.LEGACY_DEMO_MB_SESSION_IDS.forEach { id ->
            dao.deleteMbSession(id)
            GoogleDeviceBridge.deleteEventByGeistSyncKey(context, "mb:$id")
        }
        dao.observeMbSessions().first()
            .filter { it.scoutName in SeedData.UNKNOWN_SAMPLE_NAMES }
            .forEach { sess ->
                dao.deleteMbSession(sess.id)
                GoogleDeviceBridge.deleteEventByGeistSyncKey(context, "mb:${sess.id}")
            }

        SeedData.LEGACY_DEMO_SHIFT_IDS.forEach { id ->
            dao.deleteShift(id)
            GoogleDeviceBridge.deleteEventByGeistSyncKey(context, "shift:$id")
        }
        SeedData.LEGACY_DEMO_COUNCIL_IDS.forEach { id ->
            dao.deleteCouncilEvent(id)
            GoogleDeviceBridge.deleteEventByGeistSyncKey(context, "council:$id")
        }
    }

    fun purgeSampleDataAndResync(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            purgeUnknownSampleRecordsInternal(context)
            _googleHubState.value = _googleHubState.value.copy(
                statusMessage = "Removed all sample Scout names & demo events from app and Google Calendar."
            )
            refreshAllGoogleServices(context, silent = true)
        }
    }

    private val corePart1 = combine(
        seeded,
        dao.observeSettings(),
        dao.observeMeritBadges(),
        dao.observeScoutProgress(),
        dao.observeMbSessions(),
    ) { isSeeded, settings, badges, progress, sessions ->
        Tuple5(isSeeded, settings.associate { it.key to it.value }, badges, progress, sessions)
    }

    private val corePart2 = combine(
        dao.observeCouncilEvents(),
        dao.observeClinics(),
        dao.observeShifts(),
        dao.observeVehicles(),
        dao.observeServiceLogs(),
    ) { events, clinics, shifts, vehicles, logs ->
        Tuple5(
            events.filter { com.geist.commandcenter.data.CalendarPurviewFilter.isCouncilEventInPurview(it) },
            clinics,
            shifts,
            vehicles,
            logs,
        )
    }

    private val corePart3 = combine(
        dao.observeFamilyItems(),
        dao.observeJournalEntries(),
        dao.observeDowntimeGames(),
        dao.observePhillyTeams(),
        dao.observeGoogleAccounts(),
    ) { family, journal, games, teams, gAccounts ->
        Tuple5(family, journal, games, teams, gAccounts)
    }

    private val corePart4 = combine(
        dao.observeTimeEntries(),
        dao.observeClinicPlaybooks(),
        dao.observeCredentials(),
        dao.observeCommissionerLogs(),
    ) { timeEntries, playbooks, creds, commLogs ->
        Tuple4(timeEntries, playbooks, creds, commLogs)
    }

    val uiState: StateFlow<GeistUiState> = combine(
        corePart1,
        corePart2,
        corePart3,
        corePart4,
    ) { p1, p2, p3, p4 ->
        GeistUiState(
            isReady = p1.first,
            settings = p1.second,
            meritBadges = p1.third,
            scoutProgress = p1.fourth,
            mbSessions = p1.fifth,
            councilEvents = p2.first,
            clinics = p2.second,
            shifts = p2.third,
            vehicles = p2.fourth,
            serviceLogs = p2.fifth,
            familyItems = p3.first,
            journalEntries = p3.second,
            downtimeGames = p3.third,
            phillyTeams = p3.fourth,
            googleAccounts = p3.fifth,
            timeEntries = p4.first,
            clinicPlaybooks = p4.second,
            credentials = p4.third,
            commissionerLogs = p4.fourth,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GeistUiState())

    fun saveSetting(key: String, value: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertSetting(SettingEntity(key, value))
        }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        saveSetting("theme", if (currentlyDark) "light" else "dark")
    }

    // =========================================================================
    // Multi-Account Google Integration (Pixel Built-In + Full OAuth 2.0 APIs)
    // =========================================================================

    fun registerPixelGoogleAccount(email: String, defaultRole: String = "Personal") {
        val clean = email.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getGoogleAccount(clean)
            if (existing == null) {
                dao.upsertGoogleAccount(
                    GoogleAccountEntity(
                        email = clean,
                        displayName = clean.substringBefore("@"),
                        roleLabel = inferAccountRole(clean, defaultRole),
                        source = "pixel_linked",
                        accessToken = "",
                        refreshToken = "",
                        tokenExpiresAt = 0L,
                        syncCalendar = true,
                        syncDrive = true,
                        syncTasks = false,
                        syncGmail = true,
                        addedAt = System.currentTimeMillis(),
                    )
                )
            }
            refreshAllGoogleServices(getApplication(), silent = false)
        }
    }

    private fun inferAccountRole(email: String, fallback: String): String {
        val lower = email.lowercase()
        return when {
            lower.contains("scout") || lower.contains("troop") || lower.contains("frontier") || lower.contains("pack") -> "Scouting / Frontier"
            lower.contains("derm") || lower.contains("clinic") || lower.contains("work") || lower.contains("med") -> "Work / Clinic"
            lower.contains("family") -> "Family"
            else -> fallback
        }
    }

    fun cycleGoogleAccountRole(account: GoogleAccountEntity) {
        val roles = listOf("Personal", "Scouting / Frontier", "Work / Clinic", "Family")
        val nextRole = roles[(roles.indexOf(account.roleLabel) + 1) % roles.size]
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGoogleAccount(account.copy(roleLabel = nextRole))
        }
    }

    fun setDefaultGoogleAccount(email: String) {
        val clean = email.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertSetting(SettingEntity("defaultGoogleAccountEmail", clean))
            // Clear stale per-category calendar overrides so the chosen Default Account becomes the default target immediately
            dao.upsertSetting(SettingEntity("scoutingCalendarId", ""))
            dao.upsertSetting(SettingEntity("clinicCalendarId", ""))
            dao.upsertSetting(SettingEntity("familyCalendarId", ""))
            _googleHubState.value = _googleHubState.value.copy(
                statusMessage = "Set $clean as your Default Google Account for Calendar, Drive & Gmail."
            )
            refreshAllGoogleServices(getApplication(), silent = true)
        }
    }

    fun toggleGoogleAccountService(account: GoogleAccountEntity, service: String) {
        val updated = when (service) {
            "calendar" -> account.copy(syncCalendar = !account.syncCalendar)
            "drive" -> account.copy(syncDrive = !account.syncDrive)
            "gmail" -> account.copy(syncGmail = !account.syncGmail)
            else -> account
        }
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertGoogleAccount(updated)
            refreshAllGoogleServices(getApplication(), silent = true)
        }
    }

    fun removeGoogleAccount(email: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteGoogleAccount(email)
            refreshAllGoogleServices(getApplication(), silent = true)
        }
    }

    fun authorizePixelAccountNativeOAuth(
        activity: Activity,
        email: String,
        defaultRole: String = "Personal",
    ) {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty()) return
        _googleHubState.value = _googleHubState.value.copy(
            syncing = true,
            statusMessage = "Authorizing $cleanEmail (Calendar, Drive & Gmail)...",
        )
        val account = Account(cleanEmail, "com.google")
        val am = AccountManager.get(activity)
        am.getAuthToken(
            account,
            GoogleWorkspaceRestClient.ANDROID_AUTH_TOKEN_TYPE,
            null,
            activity,
            { future ->
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        val bundle = future.result
                        var token = bundle?.getString(AccountManager.KEY_AUTHTOKEN).orEmpty()
                        if (token.isNotBlank()) {
                            var ttlSec = GoogleWorkspaceRestClient.inspectTokenRemainingSeconds(token)
                            if (ttlSec == null || ttlSec < 120L) {
                                am.invalidateAuthToken("com.google", token)
                                token = am.blockingGetAuthToken(
                                    account,
                                    GoogleWorkspaceRestClient.ANDROID_AUTH_TOKEN_TYPE,
                                    false,
                                ).orEmpty()
                                ttlSec = if (token.isNotBlank()) {
                                    GoogleWorkspaceRestClient.inspectTokenRemainingSeconds(token) ?: 3000L
                                } else {
                                    0L
                                }
                            }
                            if (token.isNotBlank()) {
                                val existing = dao.getGoogleAccount(cleanEmail)
                                dao.upsertGoogleAccount(
                                    GoogleAccountEntity(
                                        email = cleanEmail,
                                        displayName = existing?.displayName?.ifBlank { cleanEmail.substringBefore("@") }
                                            ?: cleanEmail.substringBefore("@"),
                                        roleLabel = existing?.roleLabel ?: inferAccountRole(cleanEmail, defaultRole),
                                        source = "oauth",
                                        accessToken = token,
                                        refreshToken = GoogleWorkspaceRestClient.ANDROID_NATIVE_REFRESH_MARKER,
                                        tokenExpiresAt = System.currentTimeMillis() + (ttlSec ?: 3000L) * 1000L,
                                        syncCalendar = existing?.syncCalendar ?: true,
                                        syncDrive = existing?.syncDrive ?: true,
                                        syncTasks = false,
                                        syncGmail = existing?.syncGmail ?: true,
                                        addedAt = existing?.addedAt ?: System.currentTimeMillis(),
                                    )
                                )
                                _googleHubState.value = _googleHubState.value.copy(
                                    syncing = false,
                                    statusMessage = "Authorized $cleanEmail natively (Calendar, Drive & Gmail active)!",
                                )
                                runCatching { tryNewPhoneAutoRestoreFromDriveInternal(cleanEmail, token) }
                                refreshAllGoogleServices(getApplication(), silent = true)
                                return@launch
                            }
                        }
                        val errMsg = bundle?.getString(AccountManager.KEY_ERROR_MESSAGE)
                            ?: "No OAuth token returned"
                        registerPixelGoogleAccount(cleanEmail, defaultRole)
                        _googleHubState.value = _googleHubState.value.copy(
                            syncing = false,
                            statusMessage = "Google API auth incomplete for $cleanEmail ($errMsg). Ensure Calendar, Drive & Gmail APIs are enabled & $cleanEmail is in Audience → Test users.",
                        )
                    } catch (_: OperationCanceledException) {
                        registerPixelGoogleAccount(cleanEmail, defaultRole)
                        _googleHubState.value = _googleHubState.value.copy(
                            syncing = false,
                            statusMessage = "Google API prompt canceled for $cleanEmail (Pixel Calendar & Drive still linked).",
                        )
                    } catch (e: Exception) {
                        registerPixelGoogleAccount(cleanEmail, defaultRole)
                        _googleHubState.value = _googleHubState.value.copy(
                            syncing = false,
                            statusMessage = "Google API auth failed for $cleanEmail (${e.message ?: e.javaClass.simpleName}). Check Calendar/Drive/Gmail APIs & Test users in Cloud Console.",
                        )
                    }
                }
            },
            null,
        )
    }

    fun startGoogleOAuthFlow(context: Context, clientId: String, loginHintEmail: String? = null) {
        val cleanId = GoogleWorkspaceRestClient.resolveClientId(clientId)
        val verifier = GoogleWorkspaceRestClient.generatePkceVerifier()
        val challenge = GoogleWorkspaceRestClient.computePkceChallenge(verifier)
        val stateNonce = UUID.randomUUID().toString().take(12)

        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertSetting(SettingEntity("googleOAuthClientId", cleanId))
            dao.upsertSetting(SettingEntity("oauth_pkce_verifier", verifier))
            dao.upsertSetting(SettingEntity("oauth_pkce_state", stateNonce))

            val authUri = GoogleWorkspaceRestClient.buildAuthorizationUri(
                clientId = cleanId,
                codeChallenge = challenge,
                stateNonce = stateNonce,
                loginHintEmail = loginHintEmail,
            )
            val browserIntent = Intent(Intent.ACTION_VIEW, authUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(browserIntent)
        }
    }

    fun handleOAuthRedirectUri(uri: Uri?) {
        if (uri == null) return
        val validScheme = uri.scheme == "com.geist.commandcenter" ||
            uri.scheme?.startsWith("com.googleusercontent.apps.") == true
        val validTarget = uri.path == "/oauth2redirect" || uri.host == "oauth2redirect"
        if (!validScheme || !validTarget) return

        val code = uri.getQueryParameter("code")
        val err = uri.getQueryParameter("error")
        if (!err.isNullOrBlank()) {
            _googleHubState.value = _googleHubState.value.copy(statusMessage = "Google sign-in canceled or declined ($err).")
            return
        }
        if (code.isNullOrBlank() || code == lastHandledOAuthCode) return
        lastHandledOAuthCode = code

        viewModelScope.launch(Dispatchers.IO) {
            _googleHubState.value = _googleHubState.value.copy(
                syncing = true,
                statusMessage = "Completing Google account authorization...",
            )
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val clientId = GoogleWorkspaceRestClient.resolveClientId(settingsMap["googleOAuthClientId"])
            val verifier = settingsMap["oauth_pkce_verifier"].orEmpty()

            val res = GoogleWorkspaceRestClient.exchangeAuthCodeForAccount(
                clientId = clientId,
                code = code,
                codeVerifier = verifier,
            )
            res.fold(
                onSuccess = { newAcc ->
                    val existing = dao.getGoogleAccount(newAcc.email)
                    val merged = newAcc.copy(
                        roleLabel = existing?.roleLabel ?: inferAccountRole(newAcc.email, "Personal"),
                        refreshToken = newAcc.refreshToken.ifBlank { existing?.refreshToken.orEmpty() },
                        syncTasks = false,
                    )
                    dao.upsertGoogleAccount(merged)
                    _googleHubState.value = _googleHubState.value.copy(
                        syncing = false,
                        statusMessage = "Connected ${merged.email} (Calendar, Drive & Gmail ready)!",
                    )
                    runCatching { tryNewPhoneAutoRestoreFromDriveInternal(merged.email, merged.accessToken) }
                    refreshAllGoogleServices(getApplication(), silent = true)
                },
                onFailure = { e ->
                    _googleHubState.value = _googleHubState.value.copy(
                        syncing = false,
                        statusMessage = e.message ?: "OAuth token exchange failed.",
                    )
                },
            )
        }
    }

    fun purgeAllGeistEventsFromGoogleCalendars(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _googleHubState.value = _googleHubState.value.copy(
                syncing = true,
                statusMessage = "Removing all app-added events from your Google Calendars...",
            )
            val removed = purgeAllGeistEventsFromGoogleCalendarsInternal(context)
            _googleHubState.value = _googleHubState.value.copy(syncing = false)
            refreshAllGoogleServices(context, silent = true)
            _googleHubState.value = _googleHubState.value.copy(
                statusMessage = if (removed > 0) {
                    "Removed $removed app-added event(s) from Google Calendar · Manual-Only mode active."
                } else {
                    "Google Calendar is clean (0 app-added events remaining) · Manual-Only mode active."
                }
            )
        }
    }

    private suspend fun purgeAllGeistEventsFromGoogleCalendarsInternal(context: Context): Int {
        var totalRemoved = 0
        if (GoogleDeviceBridge.hasCalendarReadPermission(context) && GoogleDeviceBridge.hasCalendarWritePermission(context)) {
            totalRemoved += GoogleDeviceBridge.purgeAllGeistAddedEventsFromPixelCalendar(context)
            dao.upsertSetting(SettingEntity("purgedAllGeistGCalEvents_v310", "true"))
        }
        val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
        val clientId = settingsMap["googleOAuthClientId"].orEmpty()
        for (acc in dao.getAllGoogleAccounts()) {
            if (acc.source == "oauth" && acc.accessToken.isNotBlank()) {
                val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, acc, context)
                if (fresh != null) {
                    totalRemoved += GoogleWorkspaceRestClient.purgeAllGeistAddedEventsFromOAuthCalendar(fresh.accessToken)
                    dao.upsertSetting(SettingEntity("purgedAllGeistGCalEvents_v310", "true"))
                }
            }
        }
        return totalRemoved
    }

    fun refreshAllGoogleServices(context: Context, silent: Boolean = false) {
        if (_googleHubState.value.syncing) return
        viewModelScope.launch(Dispatchers.IO) {
            _googleHubState.value = _googleHubState.value.copy(
                syncing = true,
                statusMessage = if (silent) _googleHubState.value.statusMessage else "Syncing your linked Calendar, Drive & Gmail accounts...",
            )

            val preSettings = dao.observeSettings().first().associate { it.key to it.value }
            if (preSettings["purgedAllGeistGCalEvents_v310"] != "true" &&
                (GoogleDeviceBridge.hasCalendarWritePermission(context) || dao.getAllGoogleAccounts().any { it.source == "oauth" && it.accessToken.isNotBlank() })
            ) {
                purgeAllGeistEventsFromGoogleCalendarsInternal(context)
            }

            // Strictly sync ONLY accounts explicitly linked by the user (never auto-scrape unknown device accounts)
            val allAccounts = dao.getAllGoogleAccounts()
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val clientId = settingsMap["googleOAuthClientId"].orEmpty()
            val onlyOwnedCalendars = settingsMap["onlyOwnedCalendars"] == "true"

            val linkedEmails = allAccounts.map { it.email }.toSet()
            val enabledCalEmails = allAccounts.filter { it.syncCalendar }.map { it.email }.toSet()

            val pixelCalendars = GoogleDeviceBridge.readPixelGoogleCalendars(
                context = context,
                linkedAccountEmails = linkedEmails,
                onlyOwnedCalendars = onlyOwnedCalendars,
            )

            val mergedEvents = mutableListOf<UnifiedGoogleEvent>()
            mergedEvents.addAll(
                GoogleDeviceBridge.readUpcomingPixelEvents(
                    context = context,
                    enabledAccounts = enabledCalEmails,
                    onlyOwnedCalendars = onlyOwnedCalendars,
                )
            )

            val allGmail = mutableListOf<GmailMessageSummary>()

            for (acc in allAccounts) {
                if (acc.source == "oauth" && acc.accessToken.isNotBlank()) {
                    val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, acc, context)
                    if (fresh != null) {
                        if (fresh.accessToken != acc.accessToken) {
                            dao.upsertGoogleAccount(fresh)
                        }
                        if (fresh.syncCalendar) {
                            mergedEvents.addAll(
                                GoogleWorkspaceRestClient.fetchCalendarEvents(
                                    account = fresh,
                                    accessToken = fresh.accessToken,
                                    onlyOwnedCalendars = onlyOwnedCalendars,
                                    knownUserEmails = linkedEmails,
                                )
                            )
                        }
                        if (fresh.syncGmail) {
                            allGmail.addAll(GoogleWorkspaceRestClient.fetchRecentGmailThreads(fresh, fresh.accessToken))
                        }
                        if (fresh.syncDrive &&
                            settingsMap[com.geist.commandcenter.data.CoCaptainCloudRoomEngine.SETTINGS_KEY_CLOUD_AUTO_ENABLED] != "false"
                        ) {
                            runCatching { syncCoCaptainCloudRoomInternal(fresh.accessToken) }
                        }
                    }
                }
            }

            val sortedEvents = mergedEvents.sortedBy { it.startMillis }
                .distinctBy { "${it.title.lowercase()}|${it.dateIso}|${it.timeLabel}" }

            // Run Hands-Free Autopilot Engine (Auto-Import Calendar/Gmail, Auto-Mileage, Weekly Routines)
            val autopilotSummary = AutopilotEngine.runFullCycle(
                dao = dao,
                unifiedEvents = sortedEvents,
                gmailMessages = allGmail,
            )

            // Refresh smart Pixel Leave-By commute & Morning/Evening Anchor notifications
            GeistNotificationScheduler.refreshSmartAlarms(
                context = context,
                shifts = dao.observeShifts().first(),
                clinics = dao.observeClinics().first(),
                journalEntries = dao.observeJournalEntries().first(),
                settings = dao.observeSettings().first().associate { it.key to it.value },
            )

            if (autopilotSummary.totalActions > 0) {
                scheduleAutoDriveBackup()
            }

            val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
            val autoNote = if (autopilotSummary.totalActions > 0) {
                " · Autopilot handled ${autopilotSummary.totalActions} item(s)"
            } else {
                ""
            }
            val summary = when {
                allAccounts.isEmpty() && sortedEvents.isEmpty() -> "Tap 'Scan Calendars' or '+ Authorize' to load all Google Calendar events$autoNote."
                else -> "Synced ${sortedEvents.size} Calendar events across all calendars & ${allGmail.size} Gmail at $stamp$autoNote"
            }

            _googleHubState.value = GoogleHubUiState(
                syncing = false,
                pixelCalendars = pixelCalendars,
                unifiedEvents = sortedEvents,
                googleTasks = emptyList(),
                gmailMessages = allGmail,
                statusMessage = summary,
            )
        }
    }

    fun resolveTargetPixelCalendar(
        context: Context,
        category: String, // scouting | clinic | family
    ): PixelGoogleCalendar? {
        val enabledEmails = uiState.value.googleAccounts.filter { it.syncCalendar }.map { it.email }.toSet()
        val onlyOwned = uiState.value.settings["onlyOwnedCalendars"] == "true"
        val writable = GoogleDeviceBridge.readPixelGoogleCalendars(
            context = context,
            linkedAccountEmails = enabledEmails,
            onlyOwnedCalendars = onlyOwned,
        ).filter { it.canWrite }
        if (writable.isEmpty()) return null

        val settingsMap = uiState.value.settings
        val defaultEmail = settingsMap["defaultGoogleAccountEmail"].orEmpty().ifBlank { DEFAULT_GOOGLE_ACCOUNT_EMAIL }
        val prefKey = when (category) {
            "scouting" -> "scoutingCalendarId"
            "clinic" -> "clinicCalendarId"
            else -> "familyCalendarId"
        }
        val savedId = settingsMap[prefKey]?.toLongOrNull()
        if (savedId != null) {
            writable.find { it.id == savedId }?.let { return it }
        }

        val roleTarget = when (category) {
            "scouting" -> "Scouting / Frontier"
            "clinic" -> "Work / Clinic"
            else -> "Family"
        }
        val accountsByEmail = uiState.value.googleAccounts.associateBy { it.email.lowercase() }

        // 1. Match explicit specialized account role label if user tagged a secondary account
        writable.filter { accountsByEmail[it.accountEmail.lowercase()]?.roleLabel == roleTarget }
            .sortedByDescending { it.isPrimary }
            .firstOrNull()?.let { return it }

        // 2. Prefer the user's Default Google Account (Geisty3@gmail.com by default) primary calendar
        writable.filter { it.accountEmail.equals(defaultEmail, ignoreCase = true) }
            .sortedByDescending { it.isPrimary }
            .firstOrNull()?.let { return it }

        // 3. Match calendar display name keyword
        val keyword = when (category) {
            "scouting" -> listOf("scout", "troop", "frontier", "merit")
            "clinic" -> listOf("derm", "clinic", "work", "shift")
            else -> listOf("family", "kids", "sports")
        }
        writable.firstOrNull { cal ->
            keyword.any { kw -> cal.displayName.contains(kw, ignoreCase = true) || cal.accountEmail.contains(kw, ignoreCase = true) }
        }?.let { return it }

        // 4. Fallback to primary writable Google Calendar
        return writable.firstOrNull { it.isPrimary } ?: writable.first()
    }

    private suspend fun writeOrPushEventToConnectedCalendar(
        context: Context,
        category: String,
        title: String,
        description: String,
        location: String,
        dateIso: String,
        startTime24: String,
        endTime24: String,
        reminderMinutes: Int,
        syncKey: String,
        candidateNotes: String = "",
        clinicName: String? = null,
        clinicAddress: String? = null,
        badgeName: String? = null,
        openIntentFallback: Boolean = false,
    ): String? {
        if (!dateIso.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) return null

        // Hard Zero-Clutter Check against all currently loaded unified Google Calendar events
        val alreadyLoaded = com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
            existingEvents = _googleHubState.value.unifiedEvents,
            dateIso = dateIso,
            candidateTitle = title,
            syncKey = syncKey,
            candidateNotes = candidateNotes,
            clinicName = clinicName,
            clinicAddress = clinicAddress,
            badgeName = badgeName,
        )
        if (alreadyLoaded) {
            return "SKIPPED_ALREADY_ON_CALENDAR"
        }

        // 1. Zero-setup Pixel on-device Google Calendar provider (works across all signed-in Google accounts)
        if (GoogleDeviceBridge.hasCalendarWritePermission(context)) {
            val targetCal = resolveTargetPixelCalendar(context, category)
            if (targetCal != null) {
                val res = GoogleDeviceBridge.upsertEventInPixelCalendar(
                    context = context,
                    calendarId = targetCal.id,
                    title = title,
                    description = description,
                    location = location,
                    dateIso = dateIso,
                    startTime24 = startTime24,
                    endTime24 = endTime24,
                    reminderMinutesBefore = reminderMinutes,
                    syncKey = syncKey,
                    candidateNotes = candidateNotes,
                    clinicName = clinicName,
                    clinicAddress = clinicAddress,
                    badgeName = badgeName,
                )
                if (res.isSuccess) {
                    val insertedId = res.getOrDefault(-1L)
                    if (insertedId == -1L) return "SKIPPED_ALREADY_ON_CALENDAR"
                    refreshAllGoogleServices(context, silent = true)
                    return "${targetCal.displayName} (${targetCal.accountEmail})"
                }
            }
        }

        // 2. OAuth REST Calendar API fallback if authorized without device Calendar permission
        val allAccs = dao.getAllGoogleAccounts().filter { it.syncCalendar && it.source == "oauth" && it.accessToken.isNotBlank() }
        if (allAccs.isNotEmpty()) {
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val clientId = settingsMap["googleOAuthClientId"].orEmpty()
            val defaultEmail = settingsMap["defaultGoogleAccountEmail"].orEmpty().ifBlank { DEFAULT_GOOGLE_ACCOUNT_EMAIL }
            val roleTarget = when (category) {
                "scouting" -> "Scouting / Frontier"
                "clinic" -> "Work / Clinic"
                else -> "Family"
            }
            val chosen = allAccs.firstOrNull { it.roleLabel == roleTarget }
                ?: allAccs.firstOrNull { it.email.equals(defaultEmail, ignoreCase = true) }
                ?: allAccs.first()
            val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, chosen, context)
            if (fresh != null) {
                val pushed = GoogleWorkspaceRestClient.pushCalendarEvent(
                    accessToken = fresh.accessToken,
                    title = title,
                    description = description,
                    location = location,
                    dateIso = dateIso,
                    startTime24 = startTime24,
                    endTime24 = endTime24,
                    syncKey = syncKey,
                    candidateNotes = candidateNotes,
                    clinicName = clinicName,
                    clinicAddress = clinicAddress,
                    badgeName = badgeName,
                )
                if (pushed.isSuccess) {
                    val createdNew = pushed.getOrDefault(false)
                    if (!createdNew) return "SKIPPED_ALREADY_ON_CALENDAR"
                    refreshAllGoogleServices(context, silent = true)
                    return fresh.email
                }
            }
        }

        if (openIntentFallback) {
            GoogleDeviceBridge.openPreFilledCalendarInsertIntent(
                context = context,
                title = title,
                description = description,
                location = location,
                dateIso = dateIso,
                startTime24 = startTime24,
                endTime24 = endTime24,
            )
            return "Google Calendar app"
        }
        return null
    }

    fun syncMbSessionToGoogleCalendar(context: Context, session: MbSessionEntity, openFallback: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val badge = uiState.value.meritBadges.find { it.id == session.badgeId }
            val bName = badge?.name ?: session.badgeId
            val prereqText = badge?.prerequisitesList()?.takeIf { it.isNotEmpty() }?.joinToString("\n• ", prefix = "\nPrerequisites:\n• ").orEmpty()
            val calLabel = writeOrPushEventToConnectedCalendar(
                context = context,
                category = "scouting",
                title = "MB Counseling: $bName — ${session.scoutName} (${session.format})",
                description = "Scouting America Merit Badge Counseling ($bName). ${session.notes}$prereqText".trim(),
                location = session.locationOrLink,
                dateIso = session.dateIso,
                startTime24 = session.startTime,
                endTime24 = session.endTime.ifBlank { "19:30" },
                reminderMinutes = 20,
                syncKey = "mb:${session.id}",
                candidateNotes = session.notes,
                badgeName = bName,
                openIntentFallback = openFallback,
            )
            if (calLabel == "SKIPPED_ALREADY_ON_CALENDAR") {
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "'$bName — ${session.scoutName}' is already on your Google Calendar (skipped duplicate)."
                )
            } else if (calLabel != null) {
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "Added '$bName — ${session.scoutName}' to $calLabel"
                )
            }
        }
    }

    fun syncShiftToGoogleCalendar(context: Context, shift: ShiftEntity, openFallback: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val clinic = uiState.value.clinics.find { it.id == shift.clinicId }
            val cName = clinic?.name ?: shift.clinicId
            val loc = clinic?.address?.ifBlank { "Dermatology Partners $cName" } ?: "Dermatology Partners $cName"
            val reminder = (clinic?.estDriveMinutes ?: 30) + shift.bufferMinutes + 10
            val deduct = uiState.value.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
            val rate = uiState.value.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
            val reimbMi = CommuteMath.reimbursableMiles(shift.roundTripMiles, deduct, shift.clinicId)
            val payout = CommuteMath.formatUsd(CommuteMath.reimbursementDollars(shift.roundTripMiles, deduct, rate, shift.clinicId))
            val reimbDesc = if (CommuteMath.isClinicReimbursable(shift.clinicId)) {
                "Reimbursable: $reimbMi mi = $payout"
            } else {
                "Non-Reimbursable Home Cluster ($0.00)"
            }
            val calLabel = writeOrPushEventToConnectedCalendar(
                context = context,
                category = "clinic",
                title = "Derm Partners Shift — $cName",
                description = "Leave Birdsboro (19508) by ${CommuteMath.formatTime12h(shift.leaveBy)} (Car: ${shift.roundTripMiles} mi RT · $reimbDesc · ${clinic?.routeNote.orEmpty()}). ${shift.notes}".trim(),
                location = loc,
                dateIso = shift.dateIso,
                startTime24 = shift.startTime,
                endTime24 = shift.endTime.ifBlank { "16:30" },
                reminderMinutes = reminder,
                syncKey = "shift:${shift.id}",
                candidateNotes = shift.notes,
                clinicName = cName,
                clinicAddress = clinic?.address,
                openIntentFallback = openFallback,
            )
            if (calLabel == "SKIPPED_ALREADY_ON_CALENDAR") {
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "$cName shift on ${shift.dateIso} is already on your Google Calendar (skipped duplicate)."
                )
            } else if (calLabel != null) {
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "Added $cName shift (Leave by ${CommuteMath.formatTime12h(shift.leaveBy)}) to $calLabel"
                )
            }
        }
    }

    fun syncCouncilEventToGoogleCalendar(context: Context, event: CouncilEventEntity, openFallback: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val sTime = event.time.ifBlank { "19:00" }
            val eTime = runCatching { LocalTime.parse(sTime).plusMinutes(90).toString() }.getOrDefault("20:30")
            val calLabel = writeOrPushEventToConnectedCalendar(
                context = context,
                category = "scouting",
                title = "[${event.district}] ${event.title}",
                description = "Hawk Mountain Council (${event.roleTag}). ${event.notes}".trim(),
                location = event.location,
                dateIso = event.dateIso,
                startTime24 = sTime,
                endTime24 = eTime,
                reminderMinutes = 30,
                syncKey = "council:${event.id}",
                candidateNotes = event.notes,
                openIntentFallback = openFallback,
            )
            if (calLabel == "SKIPPED_ALREADY_ON_CALENDAR") {
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "'${event.title}' is already on your Google Calendar (skipped duplicate)."
                )
            } else if (calLabel != null) {
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "Added '${event.title}' to $calLabel"
                )
            }
        }
    }

    fun syncFamilyItemToGoogleCalendar(context: Context, item: FamilyItemEntity, openFallback: Boolean = true) {
        if (item.dueDateIso.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val calLabel = writeOrPushEventToConnectedCalendar(
                context = context,
                category = "family",
                title = "[${item.lane.replaceFirstChar { it.uppercase() }}] ${item.title}",
                description = "${item.subtag} — ${item.notes}".trim(' ', '—'),
                location = "",
                dateIso = item.dueDateIso,
                startTime24 = "09:00",
                endTime24 = "10:00",
                reminderMinutes = 30,
                syncKey = "family:${item.id}",
                candidateNotes = item.notes,
                openIntentFallback = openFallback,
            )
            if (calLabel == "SKIPPED_ALREADY_ON_CALENDAR") {
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "'${item.title}' is already on your Google Calendar (skipped duplicate)."
                )
            } else if (calLabel != null) {
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "Added '${item.title}' to $calLabel"
                )
            }
        }
    }

    fun pushAllSchedulesToPixelCalendar(context: Context, calendar: PixelGoogleCalendar? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            // 1. Clean up any legacy duplicate [GEIST_ID] copies first
            val pruned = GoogleDeviceBridge.pruneDuplicateGeistEventsInPixelCalendar(context)

            val current = uiState.value
            val badgeMap = current.meritBadges.associateBy { it.id }
            val clinicMap = current.clinics.associateBy { it.id }
            val existingUnified = _googleHubState.value.unifiedEvents
            var addedCount = 0
            var skippedExistingCount = 0

            val scoutingCal = calendar ?: resolveTargetPixelCalendar(context, "scouting")
            val clinicCal = calendar ?: resolveTargetPixelCalendar(context, "clinic")
            val familyCal = calendar ?: resolveTargetPixelCalendar(context, "family")

            if (scoutingCal != null) {
                current.mbSessions.forEach { s ->
                    val badge = badgeMap[s.badgeId]
                    val bName = badge?.name ?: s.badgeId
                    val title = "MB Counseling: $bName — ${s.scoutName} (${s.format})"
                    if (com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                            existingEvents = existingUnified,
                            dateIso = s.dateIso,
                            candidateTitle = title,
                            syncKey = "mb:${s.id}",
                            candidateNotes = s.notes,
                            badgeName = bName,
                        )
                    ) {
                        skippedExistingCount++
                        return@forEach
                    }
                    val prereqText = badge?.prerequisitesList()?.takeIf { it.isNotEmpty() }?.joinToString("\n• ", prefix = "\nPrerequisites:\n• ").orEmpty()
                    val res = GoogleDeviceBridge.upsertEventInPixelCalendar(
                        context = context,
                        calendarId = scoutingCal.id,
                        title = title,
                        description = "Scouting America Merit Badge Counseling ($bName). ${s.notes}$prereqText".trim(),
                        location = s.locationOrLink,
                        dateIso = s.dateIso,
                        startTime24 = s.startTime,
                        endTime24 = s.endTime.ifBlank { "19:30" },
                        reminderMinutesBefore = 20,
                        syncKey = "mb:${s.id}",
                        candidateNotes = s.notes,
                        badgeName = bName,
                    )
                    if (res.isSuccess && res.getOrDefault(-1L) > 0L) addedCount++ else skippedExistingCount++
                }

                current.councilEvents
                    .filter { com.geist.commandcenter.data.CalendarPurviewFilter.isCouncilEventInPurview(it) }
                    .forEach { ev ->
                    val title = "[${ev.district}] ${ev.title}"
                    if (com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                            existingEvents = existingUnified,
                            dateIso = ev.dateIso,
                            candidateTitle = title,
                            syncKey = "council:${ev.id}",
                            candidateNotes = ev.notes,
                        )
                    ) {
                        skippedExistingCount++
                        return@forEach
                    }
                    val sTime = ev.time.ifBlank { "19:00" }
                    val eTime = runCatching { LocalTime.parse(sTime).plusMinutes(90).toString() }.getOrDefault("20:30")
                    val res = GoogleDeviceBridge.upsertEventInPixelCalendar(
                        context = context,
                        calendarId = scoutingCal.id,
                        title = title,
                        description = "Hawk Mountain Council (${ev.roleTag}). ${ev.notes}".trim(),
                        location = ev.location,
                        dateIso = ev.dateIso,
                        startTime24 = sTime,
                        endTime24 = eTime,
                        reminderMinutesBefore = 30,
                        syncKey = "council:${ev.id}",
                        candidateNotes = ev.notes,
                    )
                    if (res.isSuccess && res.getOrDefault(-1L) > 0L) addedCount++ else skippedExistingCount++
                }
            }

            if (clinicCal != null) {
                val deduct = current.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
                val rate = current.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
                current.shifts.forEach { sh ->
                    val clinic = clinicMap[sh.clinicId]
                    val cName = clinic?.name ?: sh.clinicId
                    val title = "Derm Partners Shift — $cName"
                    if (com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                            existingEvents = existingUnified,
                            dateIso = sh.dateIso,
                            candidateTitle = title,
                            syncKey = "shift:${sh.id}",
                            candidateNotes = sh.notes,
                            clinicName = cName,
                            clinicAddress = clinic?.address,
                        )
                    ) {
                        skippedExistingCount++
                        return@forEach
                    }
                    val loc = clinic?.address?.ifBlank { "Dermatology Partners $cName" } ?: "Dermatology Partners $cName"
                    val reminder = (clinic?.estDriveMinutes ?: 30) + sh.bufferMinutes + 10
                    val reimbMi = CommuteMath.reimbursableMiles(sh.roundTripMiles, deduct, sh.clinicId)
                    val payout = CommuteMath.formatUsd(CommuteMath.reimbursementDollars(sh.roundTripMiles, deduct, rate, sh.clinicId))
                    val reimbDesc = if (CommuteMath.isClinicReimbursable(sh.clinicId)) {
                        "Reimbursable: $reimbMi mi = $payout"
                    } else {
                        "Non-Reimbursable Home Cluster ($0.00)"
                    }
                    val res = GoogleDeviceBridge.upsertEventInPixelCalendar(
                        context = context,
                        calendarId = clinicCal.id,
                        title = title,
                        description = "Leave Birdsboro (19508) by ${CommuteMath.formatTime12h(sh.leaveBy)} (Car: ${sh.roundTripMiles} mi RT · $reimbDesc · ${clinic?.routeNote.orEmpty()}). ${sh.notes}".trim(),
                        location = loc,
                        dateIso = sh.dateIso,
                        startTime24 = sh.startTime,
                        endTime24 = sh.endTime.ifBlank { "16:30" },
                        reminderMinutesBefore = reminder,
                        syncKey = "shift:${sh.id}",
                        candidateNotes = sh.notes,
                        clinicName = cName,
                        clinicAddress = clinic?.address,
                    )
                    if (res.isSuccess && res.getOrDefault(-1L) > 0L) addedCount++ else skippedExistingCount++
                }
            }

            if (familyCal != null) {
                current.familyItems.filter { !it.completed && it.dueDateIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) }.forEach { fi ->
                    val title = "[${fi.lane.replaceFirstChar { it.uppercase() }}] ${fi.title}"
                    if (com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                            existingEvents = existingUnified,
                            dateIso = fi.dueDateIso,
                            candidateTitle = title,
                            syncKey = "family:${fi.id}",
                            candidateNotes = fi.notes,
                        )
                    ) {
                        skippedExistingCount++
                        return@forEach
                    }
                    val res = GoogleDeviceBridge.upsertEventInPixelCalendar(
                        context = context,
                        calendarId = familyCal.id,
                        title = title,
                        description = "${fi.subtag} — ${fi.notes}".trim(' ', '—'),
                        location = "",
                        dateIso = fi.dueDateIso,
                        startTime24 = "09:00",
                        endTime24 = "10:00",
                        reminderMinutesBefore = 30,
                        syncKey = "family:${fi.id}",
                        candidateNotes = fi.notes,
                    )
                    if (res.isSuccess && res.getOrDefault(-1L) > 0L) addedCount++ else skippedExistingCount++
                }
            }

            val prunedNote = if (pruned > 0) " · Cleaned $pruned duplicate(s)" else ""
            _googleHubState.value = _googleHubState.value.copy(
                statusMessage = "Added $addedCount new event(s) · Skipped $skippedExistingCount already on Google Calendar$prunedNote"
            )
            refreshAllGoogleServices(context, silent = true)
        }
    }

    fun saveSyncBackupToSafUri(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
                val payload = GoogleDeviceBridge.exportUniversalSyncJson(uiState.value)
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Unable to write to chosen Google Drive file.")
                dao.upsertSetting(SettingEntity("persistedDriveUri", uri.toString()))
                val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                dao.upsertSetting(SettingEntity("lastDriveSyncLabel", "Synced to Pixel Google Drive at $stamp"))
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "Saved full Command Center backup to Google Drive ($stamp)!"
                )
            }.onFailure { err ->
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = err.message ?: "Google Drive save failed."
                )
            }
        }
    }

    fun quickSyncToPersistedDriveUri(context: Context): Boolean {
        val uriStr = uiState.value.settings["persistedDriveUri"].orEmpty()
        if (uriStr.isBlank()) return false
        saveSyncBackupToSafUri(context, Uri.parse(uriStr))
        return true
    }

    fun restoreSyncBackupFromSafUri(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Could not read selected Google Drive backup.")
                val imported = GoogleDeviceBridge.importUniversalSyncJson(dao, json)
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = "Merged $imported records from Google Drive backup!"
                )
            }.onFailure { err ->
                _googleHubState.value = _googleHubState.value.copy(
                    statusMessage = err.message ?: "Google Drive restore failed."
                )
            }
        }
    }

    fun pushCloudDriveOAuth(account: GoogleAccountEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val clientId = uiState.value.settings["googleOAuthClientId"].orEmpty()
            val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, account, getApplication())
            if (fresh == null) {
                _googleHubState.value = _googleHubState.value.copy(statusMessage = "Authorize ${account.email} with OAuth first.")
                return@launch
            }
            val payload = GoogleDeviceBridge.exportUniversalSyncJson(uiState.value)
            GoogleWorkspaceRestClient.uploadSyncBackupToDrive(fresh.accessToken, payload).fold(
                onSuccess = {
                    val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                    _googleHubState.value = _googleHubState.value.copy(
                        statusMessage = "Synced ${GoogleWorkspaceRestClient.SYNC_FILENAME} to ${account.email} Drive ($stamp)!"
                    )
                },
                onFailure = { e ->
                    _googleHubState.value = _googleHubState.value.copy(statusMessage = e.message ?: "Drive upload failed.")
                },
            )
        }
    }

    fun pullCloudDriveOAuth(account: GoogleAccountEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val clientId = uiState.value.settings["googleOAuthClientId"].orEmpty()
            val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, account, getApplication())
            if (fresh == null) {
                _googleHubState.value = _googleHubState.value.copy(statusMessage = "Authorize ${account.email} with OAuth first.")
                return@launch
            }
            GoogleWorkspaceRestClient.downloadSyncBackupFromDrive(fresh.accessToken).fold(
                onSuccess = { json ->
                    val count = GoogleDeviceBridge.importUniversalSyncJson(dao, json)
                    _googleHubState.value = _googleHubState.value.copy(
                        statusMessage = "Pulled & merged $count records from ${account.email} Drive!"
                    )
                },
                onFailure = { e ->
                    _googleHubState.value = _googleHubState.value.copy(statusMessage = e.message ?: "Drive pull failed.")
                },
            )
        }
    }

    fun importGoogleTaskIntoLane(task: GoogleTaskSummary, lane: String) {
        addFamilyItem(
            lane = lane,
            title = task.title,
            subtag = "Google Tasks (${task.accountEmail.substringBefore("@")})",
            dueDateIso = task.dueIso,
            notes = task.notes,
        )
        _googleHubState.value = _googleHubState.value.copy(
            statusMessage = "Imported '${task.title}' into Family & Support Hub!"
        )
    }

    fun completeRemoteGoogleTask(task: GoogleTaskSummary) {
        viewModelScope.launch(Dispatchers.IO) {
            val acc = dao.getGoogleAccount(task.accountEmail) ?: return@launch
            val clientId = uiState.value.settings["googleOAuthClientId"].orEmpty()
            val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, acc, getApplication()) ?: return@launch
            GoogleWorkspaceRestClient.completeGoogleTask(fresh.accessToken, task.id).onSuccess {
                _googleHubState.value = _googleHubState.value.copy(
                    googleTasks = _googleHubState.value.googleTasks.filterNot { it.id == task.id },
                    statusMessage = "Completed '${task.title}' on ${task.accountEmail}!",
                )
            }
        }
    }

    fun pushOpenFamilyTasksToGoogleTasks(account: GoogleAccountEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val clientId = uiState.value.settings["googleOAuthClientId"].orEmpty()
            val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, account, getApplication())
            if (fresh == null) {
                _googleHubState.value = _googleHubState.value.copy(statusMessage = "Authorize ${account.email} with OAuth first.")
                return@launch
            }
            val openItems = uiState.value.familyItems.filter { !it.completed }
            var pushed = 0
            openItems.forEach { item ->
                val res = GoogleWorkspaceRestClient.createGoogleTask(
                    accessToken = fresh.accessToken,
                    title = "[${item.lane.uppercase()}] ${item.title}",
                    notes = item.notes,
                    dueDateIso = item.dueDateIso,
                )
                if (res.isSuccess) pushed++
            }
            _googleHubState.value = _googleHubState.value.copy(
                statusMessage = "Pushed $pushed Family Hub items to ${account.email} Google Tasks!"
            )
            refreshAllGoogleServices(getApplication(), silent = true)
        }
    }

    // Live Philly Sports Auto-Sync
    fun refreshPhillyScoresLive(silent: Boolean = false) {
        if (_phillySyncState.value.syncing) return
        viewModelScope.launch(Dispatchers.IO) {
            _phillySyncState.value = PhillySyncUiState(
                syncing = true,
                statusText = "Syncing live ESPN Philly scoreboard...",
            )
            val currentTeams = dao.observePhillyTeams().first()
            val result = PhillyLiveSync.fetchUpdatedTeams(currentTeams)
            result.fold(
                onSuccess = { refreshed ->
                    refreshed.forEach { dao.upsertPhillyTeam(it) }
                    val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                    _phillySyncState.value = PhillySyncUiState(
                        syncing = false,
                        statusText = "Live scores synced at $stamp",
                    )
                },
                onFailure = { err ->
                    _phillySyncState.value = PhillySyncUiState(
                        syncing = false,
                        statusText = if (silent) "Showing offline cached scores" else (err.message ?: "Offline — showing cached scores"),
                    )
                },
            )
        }
    }

    // GitHub Releases In-App Auto-Updater
    fun checkForAppUpdate(repoSlug: String, silent: Boolean = false) {
        if (_updateState.value.checking) return
        val cleanSlug = repoSlug.trim()
        if (cleanSlug.isNotBlank()) {
            saveSetting("updateRepoSlug", cleanSlug)
        }
        viewModelScope.launch(Dispatchers.IO) {
            _updateState.value = _updateState.value.copy(
                checking = true,
                statusMessage = if (silent) "" else "Checking GitHub Releases...",
            )
            val res = AppUpdater.checkLatestRelease(cleanSlug, BuildConfig.VERSION_NAME)
            res.fold(
                onSuccess = { info ->
                    val msg = if (info.isNewer) {
                        "Update ${info.tagName} is ready to install!"
                    } else {
                        "You're on the latest version (v${BuildConfig.VERSION_NAME})."
                    }
                    _updateState.value = _updateState.value.copy(
                        checking = false,
                        latestInfo = info,
                        statusMessage = if (silent && !info.isNewer) "" else msg,
                    )
                },
                onFailure = { err ->
                    _updateState.value = _updateState.value.copy(
                        checking = false,
                        statusMessage = if (silent) "" else (err.message ?: "Unable to check updates."),
                    )
                },
            )
        }
    }

    fun downloadAndInstallUpdate(context: Context, downloadUrl: String) {
        if (_updateState.value.downloading) return
        viewModelScope.launch(Dispatchers.IO) {
            _updateState.value = _updateState.value.copy(
                downloading = true,
                downloadProgress = 0,
                statusMessage = "Downloading update APK...",
            )
            val res = AppUpdater.downloadApkToCache(context, downloadUrl) { pct ->
                _updateState.value = _updateState.value.copy(downloadProgress = pct)
            }
            res.fold(
                onSuccess = { file ->
                    _updateState.value = _updateState.value.copy(
                        downloading = false,
                        downloadProgress = 100,
                        statusMessage = "Opening Android installer...",
                    )
                    AppUpdater.promptInstallApk(context, file)
                },
                onFailure = { err ->
                    _updateState.value = _updateState.value.copy(
                        downloading = false,
                        statusMessage = err.message ?: "APK download failed.",
                    )
                },
            )
        }
    }

    private fun isAutoCalendarSyncEnabled(): Boolean =
        uiState.value.settings["autoSyncToGoogleCalendar"] == "true"

    // Module 1: Weekly Rhythm & Merit Badges — Hard Guardrail Enforcement + Auto Google Calendar Sync
    fun attemptBookMbSession(
        dateIso: String,
        startTime: String,
        endTime: String,
        scoutName: String,
        badgeId: String,
        format: String,
        locationOrLink: String,
        notes: String,
    ): BookingResult {
        val rule = runCatching { WeeklyGuardrails.ruleForDate(dateIso) }.getOrNull()
            ?: return BookingResult.Error("Please select a valid date.")
        if (!rule.allowed) {
            return BookingResult.Blocked("Booking Blocked — ${rule.label}", rule.reason)
        }
        val cleanScout = scoutName.trim()
        if (cleanScout.isEmpty()) {
            return BookingResult.Error("Enter the Scout's name before scheduling.")
        }
        val appCtx = getApplication<Application>()
        val hasCalPerm = GoogleDeviceBridge.hasCalendarWritePermission(appCtx) ||
            uiState.value.googleAccounts.any { it.syncCalendar && it.source == "oauth" && it.accessToken.isNotBlank() }
        val autoSync = isAutoCalendarSyncEnabled()

        val created = MbSessionEntity(
            id = UUID.randomUUID().toString(),
            dateIso = dateIso,
            startTime = startTime,
            endTime = endTime,
            scoutName = cleanScout,
            badgeId = badgeId,
            format = format,
            locationOrLink = locationOrLink.trim(),
            notes = notes.trim(),
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertMbSession(created)
            if (autoSync) {
                syncMbSessionToGoogleCalendar(appCtx, created, openFallback = false)
            }
            scheduleAutoDriveBackup()
        }
        val calSuffix = if (autoSync && hasCalPerm) " & added to your Google Calendar!" else "."
        return BookingResult.Success("Booked $cleanScout on $dateIso at ${CommuteMath.formatTime12h(startTime)}$calSuffix")
    }

    fun deleteMbSession(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteMbSession(id)
            val appCtx = getApplication<Application>()
            if (GoogleDeviceBridge.deleteEventByGeistSyncKey(appCtx, "mb:$id") > 0) {
                refreshAllGoogleServices(appCtx, silent = true)
            }
            scheduleAutoDriveBackup()
        }
    }

    fun addScoutProgress(
        badgeId: String,
        scoutName: String,
        troop: String,
        notes: String,
        completedDateIso: String = "",
    ) {
        if (scoutName.isBlank()) return
        val cleanDate = completedDateIso.trim()
        val newId = UUID.randomUUID().toString()
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertScoutProgress(
                ScoutProgressEntity(
                    id = newId,
                    badgeId = badgeId,
                    scoutName = scoutName.trim(),
                    troop = troop.trim(),
                    status = if (cleanDate.isNotBlank()) "Completed" else "Counseling",
                    prereqsDonePipe = "",
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            if (cleanDate.isNotBlank()) {
                val raw = uiState.value.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]
                val nextJson = com.geist.commandcenter.data.CounselorScoutCompletionTracker.setCompletedDate(
                    rawJson = raw,
                    scoutProgressId = newId,
                    completedDateIso = cleanDate,
                )
                dao.upsertSetting(
                    SettingEntity(
                        key = com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY,
                        value = nextJson,
                    )
                )
            }
            scheduleAutoDriveBackup()
        }
    }

    fun toggleScoutPrereq(progress: ScoutProgressEntity, prereq: String) {
        val current = progress.doneList().toMutableList()
        if (current.contains(prereq)) current.remove(prereq) else current.add(prereq)
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertScoutProgress(
                progress.copy(
                    prereqsDonePipe = current.joinToString("||"),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun updateScoutStatus(progress: ScoutProgressEntity, status: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertScoutProgress(progress.copy(status = status, updatedAt = System.currentTimeMillis()))
            if (status == "Completed") {
                val raw = uiState.value.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]
                val map = com.geist.commandcenter.data.CounselorScoutCompletionTracker.parseCompletedDates(raw)
                if (map[progress.id].isNullOrBlank()) {
                    val nextJson = com.geist.commandcenter.data.CounselorScoutCompletionTracker.setCompletedDate(
                        rawJson = raw,
                        scoutProgressId = progress.id,
                        completedDateIso = LocalDate.now().toString(),
                    )
                    dao.upsertSetting(
                        SettingEntity(
                            key = com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY,
                            value = nextJson,
                        )
                    )
                }
            }
            scheduleAutoDriveBackup()
        }
    }

    fun setScoutBadgeCompletedDate(
        progress: ScoutProgressEntity,
        completedDateIso: String,
        markCompletedIfDated: Boolean = true,
    ) {
        val cleanDate = completedDateIso.trim()
        viewModelScope.launch(Dispatchers.IO) {
            if (cleanDate.isNotBlank() && markCompletedIfDated && progress.status != "Completed") {
                dao.upsertScoutProgress(
                    progress.copy(status = "Completed", updatedAt = System.currentTimeMillis())
                )
            }
            val raw = uiState.value.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]
            val nextJson = com.geist.commandcenter.data.CounselorScoutCompletionTracker.setCompletedDate(
                rawJson = raw,
                scoutProgressId = progress.id,
                completedDateIso = cleanDate,
            )
            dao.upsertSetting(
                SettingEntity(
                    key = com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY,
                    value = nextJson,
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun updateScoutProgressDetails(
        progress: ScoutProgressEntity,
        scoutName: String,
        troop: String,
        status: String,
        notes: String,
        completedDateIso: String,
    ) {
        val cleanName = scoutName.trim().ifBlank { progress.scoutName }
        val cleanDate = completedDateIso.trim()
        val effectiveStatus = if (cleanDate.isNotBlank() && status != "Completed" && progress.status != "Completed") {
            "Completed"
        } else {
            status
        }
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertScoutProgress(
                progress.copy(
                    scoutName = cleanName,
                    troop = troop.trim(),
                    status = effectiveStatus,
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            val raw = uiState.value.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]
            val nextJson = com.geist.commandcenter.data.CounselorScoutCompletionTracker.setCompletedDate(
                rawJson = raw,
                scoutProgressId = progress.id,
                completedDateIso = cleanDate,
            )
            dao.upsertSetting(
                SettingEntity(
                    key = com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY,
                    value = nextJson,
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun deleteScoutProgress(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteScoutProgress(id)
            val raw = uiState.value.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]
            if (!raw.isNullOrBlank()) {
                val nextJson = com.geist.commandcenter.data.CounselorScoutCompletionTracker.setCompletedDate(raw, id, "")
                dao.upsertSetting(
                    SettingEntity(
                        key = com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY,
                        value = nextJson,
                    )
                )
            }
            scheduleAutoDriveBackup()
        }
    }

    fun addCouncilEvent(
        title: String,
        dateIso: String,
        time: String,
        location: String,
        district: String,
        roleTag: String,
        notes: String,
    ) {
        if (title.isBlank()) return
        val created = CouncilEventEntity(
            id = "${com.geist.commandcenter.data.CalendarPurviewFilter.USER_ADDED_COUNCIL_PREFIX}${UUID.randomUUID()}",
            title = title.trim(),
            dateIso = dateIso,
            time = time,
            location = location.trim(),
            district = district,
            roleTag = roleTag.trim(),
            notes = notes.trim(),
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertCouncilEvent(created)
            if (isAutoCalendarSyncEnabled()) {
                syncCouncilEventToGoogleCalendar(getApplication(), created, openFallback = false)
            }
            scheduleAutoDriveBackup()
        }
    }

    fun deleteCouncilEvent(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteCouncilEvent(id)
            val appCtx = getApplication<Application>()
            if (GoogleDeviceBridge.deleteEventByGeistSyncKey(appCtx, "council:$id") > 0) {
                refreshAllGoogleServices(appCtx, silent = true)
            }
            scheduleAutoDriveBackup()
        }
    }

    // Module 2: Clinic & Commute Tracker (+ 1-Tap Batch Whole-Week Planner)
    fun logClinicShift(
        dateIso: String,
        clinic: ClinicEntity,
        startTime: String,
        endTime: String,
        bufferMinutes: Int,
        vehicleId: String,
        applyImmediately: Boolean,
        notes: String,
    ) {
        val rt = CommuteMath.roundTripMiles(clinic.oneWayMiles)
        val leaveBy = CommuteMath.computeLeaveBy24(startTime, clinic.estDriveMinutes, bufferMinutes)
        val created = ShiftEntity(
            id = UUID.randomUUID().toString(),
            dateIso = dateIso,
            clinicId = clinic.id,
            startTime = startTime,
            endTime = endTime,
            bufferMinutes = bufferMinutes,
            vehicleId = vehicleId,
            roundTripMiles = rt,
            leaveBy = leaveBy,
            mileageApplied = applyImmediately,
            notes = notes.trim(),
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertShift(created)
            markShiftCreatedFromHereInternal(created.id)
            if (applyImmediately) {
                val veh = dao.getVehicleById(vehicleId)
                if (veh != null) {
                    dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(rt).toInt()))
                }
            }
            val appCtx = getApplication<Application>()
            if (isAutoCalendarSyncEnabled()) {
                syncShiftToGoogleCalendar(appCtx, created, openFallback = false)
            }
            GeistNotificationScheduler.refreshSmartAlarms(
                context = appCtx,
                shifts = dao.observeShifts().first(),
                clinics = dao.observeClinics().first(),
                journalEntries = dao.observeJournalEntries().first(),
                settings = dao.observeSettings().first().associate { it.key to it.value },
            )
            scheduleAutoDriveBackup()
        }
    }

    private suspend fun markShiftCreatedFromHereInternal(shiftId: String) {
        val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
        val existing = com.geist.commandcenter.data.ReimbursementLedgerEngine
            .parsePipeIds(settingsMap["reimbCreatedFromHereIdsPipe"])
            .toMutableSet()
        existing.add(shiftId)
        dao.upsertSetting(
            SettingEntity(
                "reimbCreatedFromHereIdsPipe",
                com.geist.commandcenter.data.ReimbursementLedgerEngine.encodePipeIds(existing),
            )
        )
        // Also ensure it is removed from legacy pre-v3 snapshot if editing an existing date
        val legacy = com.geist.commandcenter.data.ReimbursementLedgerEngine
            .parsePipeIds(settingsMap["reimbLegacyPreV3IdsPipe"])
            .toMutableSet()
        if (legacy.remove(shiftId)) {
            dao.upsertSetting(
                SettingEntity(
                    "reimbLegacyPreV3IdsPipe",
                    com.geist.commandcenter.data.ReimbursementLedgerEngine.encodePipeIds(legacy),
                )
            )
        }
    }

    fun batchLogWeekShifts(
        dateToClinicId: Map<String, String>,
        startTime: String,
        endTime: String,
        bufferMinutes: Int,
        vehicleId: String,
    ) {
        if (dateToClinicId.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val clinicMap = dao.observeClinics().first().associateBy { it.id }
            val existingByDate = dao.observeShifts().first().associateBy { it.dateIso }
            val autoSync = isAutoCalendarSyncEnabled()

            for ((dateIso, cid) in dateToClinicId) {
                val clinic = clinicMap[cid] ?: continue
                val rt = CommuteMath.roundTripMiles(clinic.oneWayMiles)
                val leaveBy = CommuteMath.computeLeaveBy24(startTime, clinic.estDriveMinutes, bufferMinutes)
                val prev = existingByDate[dateIso]
                val shift = ShiftEntity(
                    id = prev?.id ?: UUID.randomUUID().toString(),
                    dateIso = dateIso,
                    clinicId = clinic.id,
                    startTime = startTime,
                    endTime = endTime,
                    bufferMinutes = bufferMinutes,
                    vehicleId = vehicleId,
                    roundTripMiles = rt,
                    leaveBy = leaveBy,
                    mileageApplied = prev?.mileageApplied ?: false,
                    notes = prev?.notes ?: "Batch week schedule",
                )
                dao.upsertShift(shift)
                markShiftCreatedFromHereInternal(shift.id)
                if (autoSync) {
                    syncShiftToGoogleCalendar(appCtx, shift, openFallback = false)
                }
            }

            GeistNotificationScheduler.refreshSmartAlarms(
                context = appCtx,
                shifts = dao.observeShifts().first(),
                clinics = dao.observeClinics().first(),
                journalEntries = dao.observeJournalEntries().first(),
                settings = dao.observeSettings().first().associate { it.key to it.value },
            )
            scheduleAutoDriveBackup()
        }
    }

    fun applyShiftMileage(shift: ShiftEntity) {
        if (shift.mileageApplied) return
        viewModelScope.launch(Dispatchers.IO) {
            val veh = dao.getVehicleById(shift.vehicleId)
            if (veh != null) {
                dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(shift.roundTripMiles).toInt()))
            }
            dao.upsertShift(shift.copy(mileageApplied = true))
            scheduleAutoDriveBackup()
        }
    }

    fun updateShift(
        shiftId: String,
        dateIso: String,
        clinicId: String,
        startTime: String,
        endTime: String,
        bufferMinutes: Int,
        vehicleId: String,
        customRoundTripMiles: Double? = null,
        mileageApplied: Boolean,
        notes: String,
        claimReimbursementOverride: Boolean? = null,
        alsoSyncTimeClockHours: Boolean = false,
        unpaidBreakMinutes: Int = 30,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val oldShift = dao.getShiftById(shiftId) ?: return@launch
            val clinics = dao.observeClinics().first()
            val clinic = clinics.firstOrNull { it.id == clinicId }
            val cleanDate = dateIso.trim().ifBlank { oldShift.dateIso }
            val cleanStart = startTime.trim().ifBlank { "08:00" }
            val cleanEnd = endTime.trim().ifBlank { "16:30" }
            val cleanBuf = bufferMinutes.coerceIn(0, 120)
            val cleanVehId = vehicleId.ifBlank { oldShift.vehicleId.ifBlank { "kia-2023" } }
            val defaultRt = clinic?.let { CommuteMath.roundTripMiles(it.oneWayMiles) } ?: oldShift.roundTripMiles
            val finalRt = customRoundTripMiles?.takeIf { it >= 0.0 }?.let {
                Math.round(it * 10.0) / 10.0
            } ?: defaultRt
            val leaveBy = clinic?.let {
                CommuteMath.computeLeaveBy24(cleanStart, it.estDriveMinutes, cleanBuf)
            } ?: oldShift.leaveBy

            val updated = ShiftEntity(
                id = shiftId,
                dateIso = cleanDate,
                clinicId = clinic?.id ?: clinicId,
                startTime = cleanStart,
                endTime = cleanEnd,
                bufferMinutes = cleanBuf,
                vehicleId = cleanVehId,
                roundTripMiles = finalRt,
                leaveBy = leaveBy,
                mileageApplied = mileageApplied,
                notes = notes.trim(),
            )

            // 1. Reconcile Kia Soul odometer deltas cleanly if vehicle, miles, or mileageApplied changed
            val odoDeltas = com.geist.commandcenter.data.PastShiftAuditEngine.computeVehicleOdometerAdjustments(
                oldShift = oldShift,
                newShift = updated,
            )
            for ((vId, delta) in odoDeltas) {
                val veh = dao.getVehicleById(vId)
                if (veh != null && veh.odometer > 0) {
                    dao.updateVehicle(veh.copy(odometer = (veh.odometer + delta).coerceAtLeast(0)))
                } else if (veh != null && delta > 0) {
                    dao.updateVehicle(veh.copy(odometer = delta))
                }
            }

            // 2. Save updated shift
            dao.upsertShift(updated)

            // 3. Apply explicit reimbursement claim / skip override if specified
            if (claimReimbursementOverride != null && CommuteMath.isClinicReimbursable(updated.clinicId)) {
                val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
                val claims = com.geist.commandcenter.data.ReimbursementLedgerEngine
                    .parsePipeIds(settingsMap["reimbManualClaimShiftIdsPipe"])
                    .toMutableSet()
                val skips = com.geist.commandcenter.data.ReimbursementLedgerEngine
                    .parsePipeIds(settingsMap["reimbManualSkipShiftIdsPipe"])
                    .toMutableSet()
                if (claimReimbursementOverride) {
                    skips.remove(updated.id)
                    claims.add(updated.id)
                } else {
                    claims.remove(updated.id)
                    skips.add(updated.id)
                }
                dao.upsertSetting(
                    SettingEntity(
                        "reimbManualClaimShiftIdsPipe",
                        com.geist.commandcenter.data.ReimbursementLedgerEngine.encodePipeIds(claims),
                    )
                )
                dao.upsertSetting(
                    SettingEntity(
                        "reimbManualSkipShiftIdsPipe",
                        com.geist.commandcenter.data.ReimbursementLedgerEngine.encodePipeIds(skips),
                    )
                )
            }

            // 4. Optional 1-tap Time Clock punch sync so past hours ($21.96/hr) & mileage ($0.76/mi) match
            if (alsoSyncTimeClockHours) {
                val allPunches = dao.observeTimeEntries().first()
                val existingPunch = allPunches.firstOrNull {
                    it.dateIso == oldShift.dateIso && it.clinicId == oldShift.clinicId
                } ?: allPunches.firstOrNull {
                    it.dateIso == cleanDate && it.clinicId == updated.clinicId
                }
                val inEpoch = TimeClockMath.parseDateAndHhMmToEpochMs(cleanDate, cleanStart)
                var outEpoch = TimeClockMath.parseDateAndHhMmToEpochMs(cleanDate, cleanEnd)
                if (outEpoch > 0L && outEpoch < inEpoch) outEpoch += 24L * 3600_000L
                dao.upsertTimeEntry(
                    TimeEntryEntity(
                        id = existingPunch?.id ?: UUID.randomUUID().toString(),
                        dateIso = cleanDate,
                        clinicId = updated.clinicId,
                        clockInTime = cleanStart,
                        clockOutTime = cleanEnd,
                        clockInEpochMs = inEpoch,
                        clockOutEpochMs = outEpoch,
                        breakMinutes = existingPunch?.breakMinutes ?: unpaidBreakMinutes.coerceAtLeast(0),
                        breakStartEpochMs = 0L,
                        notes = updated.notes.ifBlank { existingPunch?.notes.orEmpty() },
                    )
                )
            }

            val appCtx = getApplication<Application>()
            GeistNotificationScheduler.refreshSmartAlarms(
                context = appCtx,
                shifts = dao.observeShifts().first(),
                clinics = clinics,
                journalEntries = dao.observeJournalEntries().first(),
                settings = dao.observeSettings().first().associate { it.key to it.value },
            )
            syncWidgetAndClockNotificationInternal(dao.getActiveTimeEntry())
            scheduleAutoDriveBackup()
        }
    }

    fun syncTimePunchToClinicShift(entry: TimeEntryEntity) {
        if (entry.clinicId == "admin" || entry.clinicId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val clinics = dao.observeClinics().first()
            val clinic = clinics.firstOrNull { it.id == entry.clinicId } ?: return@launch
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val vehicleId = settingsMap["activeVehicleId"].orEmpty().ifBlank { "kia-2023" }
            val existing = dao.observeShifts().first().firstOrNull {
                it.dateIso == entry.dateIso && it.clinicId == entry.clinicId
            }
            val sTime = entry.clockInTime.ifBlank { "08:00" }
            val eTime = entry.clockOutTime.ifBlank { "16:30" }
            val rt = existing?.roundTripMiles ?: CommuteMath.roundTripMiles(clinic.oneWayMiles)
            val leaveBy = CommuteMath.computeLeaveBy24(sTime, clinic.estDriveMinutes, existing?.bufferMinutes ?: 15)
            val id = existing?.id ?: UUID.randomUUID().toString()
            dao.upsertShift(
                ShiftEntity(
                    id = id,
                    dateIso = entry.dateIso,
                    clinicId = clinic.id,
                    startTime = sTime,
                    endTime = eTime,
                    bufferMinutes = existing?.bufferMinutes ?: 15,
                    vehicleId = existing?.vehicleId ?: vehicleId,
                    roundTripMiles = rt,
                    leaveBy = leaveBy,
                    mileageApplied = existing?.mileageApplied ?: false,
                    notes = entry.notes.ifBlank { existing?.notes ?: "Synced from Time Clock" },
                )
            )
            if (existing == null) {
                markShiftCreatedFromHereInternal(id)
            }
            scheduleAutoDriveBackup()
        }
    }

    fun deleteShift(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getShiftById(id)
            if (existing != null && existing.mileageApplied) {
                val veh = dao.getVehicleById(existing.vehicleId)
                if (veh != null && veh.odometer > 0) {
                    val backout = Math.round(existing.roundTripMiles).toInt()
                    dao.updateVehicle(veh.copy(odometer = (veh.odometer - backout).coerceAtLeast(0)))
                }
            }
            dao.deleteShift(id)
            val appCtx = getApplication<Application>()
            if (GoogleDeviceBridge.deleteEventByGeistSyncKey(appCtx, "shift:$id") > 0) {
                refreshAllGoogleServices(appCtx, silent = true)
            }
            scheduleAutoDriveBackup()
        }
    }

    fun updateVehicleOdometer(vehicle: VehicleEntity, newOdo: Int) {
        if (newOdo < 0) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.updateVehicle(vehicle.copy(odometer = newOdo))
            scheduleAutoDriveBackup()
        }
    }

    fun adjustVehicleOdometer(vehicle: VehicleEntity, deltaMiles: Int) {
        val next = (vehicle.odometer + deltaMiles).coerceAtLeast(0)
        updateVehicleOdometer(vehicle, next)
    }

    fun updateVehicleGreaseAndOilSchedule(
        vehicle: VehicleEntity,
        nextGreaseOilDueOdometer: Int?,
        oilIntervalMiles: Int?,
        inspectionDueYm: String? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanInterval = (oilIntervalMiles ?: vehicle.oilIntervalMiles).coerceIn(1_000, 20_000)
            val newLastOil = if (nextGreaseOilDueOdometer != null && nextGreaseOilDueOdometer > 0) {
                (nextGreaseOilDueOdometer - cleanInterval).coerceAtLeast(0)
            } else {
                vehicle.lastOilOdometer
            }
            val newInsp = inspectionDueYm?.trim()?.takeIf { it.isNotBlank() } ?: vehicle.inspectionDue
            dao.updateVehicle(
                vehicle.copy(
                    lastOilOdometer = newLastOil,
                    oilIntervalMiles = cleanInterval,
                    inspectionDue = newInsp,
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun updateVehicleTireRotationSchedule(
        vehicle: VehicleEntity,
        nextTireDueOdometer: Int?,
        tireIntervalMiles: Int?,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanInterval = (tireIntervalMiles ?: vehicle.tireIntervalMiles).coerceIn(1_000, 30_000)
            val newLastTire = if (nextTireDueOdometer != null && nextTireDueOdometer > 0) {
                (nextTireDueOdometer - cleanInterval).coerceAtLeast(0)
            } else {
                vehicle.lastTireOdometer
            }
            dao.updateVehicle(
                vehicle.copy(
                    lastTireOdometer = newLastTire,
                    tireIntervalMiles = cleanInterval,
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun logVehicleService(vehicle: VehicleEntity, serviceType: String, dateIso: String, odometer: Int, notes: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertServiceLog(
                ServiceLogEntity(
                    id = UUID.randomUUID().toString(),
                    vehicleId = vehicle.id,
                    dateIso = dateIso,
                    serviceType = serviceType,
                    odometer = odometer,
                    notes = notes.trim(),
                )
            )
            val updatedOdo = maxOf(vehicle.odometer, odometer)
            val newOil = if (serviceType.contains("oil", ignoreCase = true)) odometer else vehicle.lastOilOdometer
            val newTire = if (serviceType.contains("tire", ignoreCase = true)) odometer else vehicle.lastTireOdometer
            dao.updateVehicle(
                vehicle.copy(
                    odometer = updatedOdo,
                    lastOilOdometer = newOil,
                    lastTireOdometer = newTire,
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    // Module 3: Family, Sports & Support Hub
    fun addFamilyItem(
        lane: String,
        title: String,
        subtag: String,
        dueDateIso: String,
        notes: String,
        customId: String? = null,
    ) {
        if (title.isBlank()) return
        val created = FamilyItemEntity(
            id = customId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
            lane = lane,
            title = title.trim(),
            subtag = subtag.trim(),
            dueDateIso = dueDateIso.trim(),
            completed = false,
            notes = notes.trim(),
            createdAt = System.currentTimeMillis(),
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFamilyItem(created)
            if (created.dueDateIso.isNotBlank() && isAutoCalendarSyncEnabled()) {
                syncFamilyItemToGoogleCalendar(getApplication(), created, openFallback = false)
            }
            scheduleAutoDriveBackup()
        }
    }

    fun toggleFamilyItem(item: FamilyItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFamilyItem(item.copy(completed = !item.completed))
            scheduleAutoDriveBackup()
        }
    }

    fun deleteFamilyItem(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteFamilyItem(id)
            val appCtx = getApplication<Application>()
            if (GoogleDeviceBridge.deleteEventByGeistSyncKey(appCtx, "family:$id") > 0) {
                refreshAllGoogleServices(appCtx, silent = true)
            }
            scheduleAutoDriveBackup()
        }
    }

    fun logDannyCatchUp(notes: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertSetting(SettingEntity("dannyLastContact", LocalDate.now().toString()))
            dao.upsertSetting(SettingEntity("dannyNotes", notes))
            scheduleAutoDriveBackup()
        }
    }

    // Module 4: Anchor Journal
    fun saveJournalEntry(
        dateIso: String,
        mode: String,
        p1: String,
        p2: String,
        p3: String,
        p4: String,
        p5: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getJournalEntry(dateIso, mode)
            val id = existing?.id ?: UUID.randomUUID().toString()
            dao.upsertJournalEntry(
                JournalEntryEntity(
                    id = id,
                    entryDateIso = dateIso,
                    mode = mode,
                    prompt1 = p1,
                    prompt2 = p2,
                    prompt3 = p3,
                    prompt4 = p4,
                    prompt5 = p5,
                    updatedAt = System.currentTimeMillis(),
                )
            )
            val appCtx = getApplication<Application>()
            GeistNotificationScheduler.refreshSmartAlarms(
                context = appCtx,
                shifts = dao.observeShifts().first(),
                clinics = dao.observeClinics().first(),
                journalEntries = dao.observeJournalEntries().first(),
                settings = dao.observeSettings().first().associate { it.key to it.value },
            )
            scheduleAutoDriveBackup()
        }
    }

    fun deleteJournalEntry(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteJournalEntry(id)
            scheduleAutoDriveBackup()
        }
    }

    // Module 5: Downtime Locker
    fun updateDowntimeGame(game: DowntimeGameEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertDowntimeGame(game)
            scheduleAutoDriveBackup()
        }
    }

    fun updatePhillyTeam(team: PhillyTeamEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertPhillyTeam(team)
            scheduleAutoDriveBackup()
        }
    }

    // =========================================================================
    // Module 6: Dedicated Time Clock & Hours Tracker
    // =========================================================================

    fun clockIn(clinicId: String, notes: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val active = dao.getActiveTimeEntry()
            if (active != null) return@launch
            val nowMs = System.currentTimeMillis()
            val todayIso = LocalDate.now().toString()
            val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            val cid = clinicId.ifBlank { "exeter" }
            val created = TimeEntryEntity(
                id = UUID.randomUUID().toString(),
                dateIso = todayIso,
                clinicId = cid,
                clockInTime = nowHhMm,
                clockOutTime = "",
                clockInEpochMs = nowMs,
                clockOutEpochMs = 0L,
                breakMinutes = 0,
                breakStartEpochMs = 0L,
                notes = notes.trim(),
            )
            dao.upsertTimeEntry(created)
            syncWidgetAndClockNotificationInternal(created)
            scheduleAutoDriveBackup()
        }
    }

    fun toggleBreak(entryId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val entry = dao.getTimeEntryById(entryId) ?: return@launch
            if (!entry.isActive) return@launch
            val nowMs = System.currentTimeMillis()
            val updated = if (entry.breakStartEpochMs > 0L) {
                val addedMin = (((nowMs - entry.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                entry.copy(
                    breakMinutes = entry.breakMinutes + addedMin,
                    breakStartEpochMs = 0L,
                )
            } else {
                entry.copy(breakStartEpochMs = nowMs)
            }
            dao.upsertTimeEntry(updated)
            syncWidgetAndClockNotificationInternal(updated)
            scheduleAutoDriveBackup()
        }
    }

    fun addQuickBreakMinutes(entryId: String, deltaMinutes: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val entry = dao.getTimeEntryById(entryId) ?: return@launch
            val nextBreak = (entry.breakMinutes + deltaMinutes).coerceAtLeast(0)
            val updated = entry.copy(breakMinutes = nextBreak)
            dao.upsertTimeEntry(updated)
            if (updated.isActive) {
                syncWidgetAndClockNotificationInternal(updated)
            }
            scheduleAutoDriveBackup()
        }
    }

    fun clockOut(
        entryId: String,
        notesOverride: String? = null,
        alsoApplyClinicMileage: Boolean = false,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val entry = dao.getTimeEntryById(entryId) ?: return@launch
            if (!entry.isActive) return@launch
            val nowMs = System.currentTimeMillis()
            val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            val extraBreak = if (entry.breakStartEpochMs > 0L && nowMs > entry.breakStartEpochMs) {
                (((nowMs - entry.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
            } else {
                0
            }
            val finalNotes = notesOverride?.trim() ?: entry.notes
            val completed = entry.copy(
                clockOutTime = nowHhMm,
                clockOutEpochMs = nowMs,
                breakMinutes = entry.breakMinutes + extraBreak,
                breakStartEpochMs = 0L,
                notes = finalNotes,
            )
            dao.upsertTimeEntry(completed)
            syncWidgetAndClockNotificationInternal(null)

            if (alsoApplyClinicMileage && completed.clinicId != "admin") {
                val allShifts = dao.observeShifts().first()
                val existingShift = allShifts.firstOrNull {
                    it.dateIso == completed.dateIso && it.clinicId == completed.clinicId
                }
                val clinics = dao.observeClinics().first()
                val clinic = clinics.firstOrNull { it.id == completed.clinicId }
                val settings = dao.observeSettings().first().associate { it.key to it.value }
                val vehicleId = settings["activeVehicleId"].orEmpty().ifBlank { "kia-2023" }

                if (existingShift != null) {
                    if (!existingShift.mileageApplied) {
                        val veh = dao.getVehicleById(existingShift.vehicleId)
                        if (veh != null) {
                            dao.updateVehicle(
                                veh.copy(odometer = veh.odometer + Math.round(existingShift.roundTripMiles).toInt())
                            )
                        }
                        dao.upsertShift(existingShift.copy(mileageApplied = true))
                    }
                } else if (clinic != null) {
                    val rt = CommuteMath.roundTripMiles(clinic.oneWayMiles)
                    val leaveBy = CommuteMath.computeLeaveBy24(completed.clockInTime, clinic.estDriveMinutes, 15)
                    val veh = dao.getVehicleById(vehicleId)
                    if (veh != null) {
                        dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(rt).toInt()))
                    }
                    val autoId = UUID.randomUUID().toString()
                    dao.upsertShift(
                        ShiftEntity(
                            id = autoId,
                            dateIso = completed.dateIso,
                            clinicId = clinic.id,
                            startTime = completed.clockInTime,
                            endTime = completed.clockOutTime,
                            bufferMinutes = 15,
                            vehicleId = vehicleId,
                            roundTripMiles = rt,
                            leaveBy = leaveBy,
                            mileageApplied = true,
                            notes = "Auto-logged from Time Clock",
                        )
                    )
                    markShiftCreatedFromHereInternal(autoId)
                }
            }
            scheduleAutoDriveBackup()
        }
    }

    private suspend fun syncWidgetAndClockNotificationInternal(activeEntry: TimeEntryEntity?) {
        val appCtx = getApplication<Application>()
        val locName = if (activeEntry == null) {
            ""
        } else if (activeEntry.clinicId == "admin") {
            "Admin"
        } else {
            dao.observeClinics().first().firstOrNull { it.id == activeEntry.clinicId }?.name ?: activeEntry.clinicId
        }
        GeistNotificationScheduler.syncActiveTimeClockNotification(appCtx, activeEntry, locName)
        GeistCommandWidgetProvider.refreshAllWidgets(appCtx)
        com.geist.commandcenter.tile.GeistQuickClockTileService.requestListeningUpdate(appCtx)
    }

    fun saveManualTimeEntry(
        existingId: String? = null,
        dateIso: String,
        clinicId: String,
        clockInTime: String,
        clockOutTime: String,
        breakMinutes: Int,
        notes: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanIn = clockInTime.trim().ifBlank { "08:00" }
            val cleanOut = clockOutTime.trim()
            val inEpoch = TimeClockMath.parseDateAndHhMmToEpochMs(dateIso, cleanIn)
            var outEpoch = if (cleanOut.isNotBlank()) {
                TimeClockMath.parseDateAndHhMmToEpochMs(dateIso, cleanOut)
            } else {
                0L
            }
            if (outEpoch > 0L && outEpoch < inEpoch) {
                outEpoch += 24L * 3600_000L
            }
            dao.upsertTimeEntry(
                TimeEntryEntity(
                    id = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    dateIso = dateIso,
                    clinicId = clinicId.ifBlank { "exeter" },
                    clockInTime = cleanIn,
                    clockOutTime = cleanOut,
                    clockInEpochMs = inEpoch,
                    clockOutEpochMs = outEpoch,
                    breakMinutes = breakMinutes.coerceAtLeast(0),
                    breakStartEpochMs = 0L,
                    notes = notes.trim(),
                )
            )
            syncWidgetAndClockNotificationInternal(dao.getActiveTimeEntry())
            scheduleAutoDriveBackup()
        }
    }

    fun deleteTimeEntry(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteTimeEntry(id)
            syncWidgetAndClockNotificationInternal(dao.getActiveTimeEntry())
            scheduleAutoDriveBackup()
        }
    }

    // =========================================================================
    // Module 7: Live Commute Weather, GPS Clinic Radar, Site Playbooks,
    // Credentials/CEUs & Frontier District Unit Commissioner Log
    // =========================================================================

    fun refreshCommuteWeather(overrideClinicId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val todayIso = LocalDate.now().toString()
            val shifts = dao.observeShifts().first()
            val clinics = dao.observeClinics().first()
            val active = dao.getActiveTimeEntry()
            val targetId = overrideClinicId
                ?: active?.clinicId
                ?: shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
                ?: shifts.filter { it.dateIso >= todayIso }.minByOrNull { it.dateIso }?.clinicId
            val targetName = clinics.firstOrNull { it.id == targetId }?.name
            val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
            val report = CommuteWeatherClient.fetchCommuteWeather(targetId, targetName, stamp)
            if (report != null) {
                _weatherReport.value = report
            }
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun checkGpsNearestClinic(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val hasFine = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasFine && !hasCoarse) return@launch

            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager ?: return@launch
            val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
            val bestLoc = providers
                .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
                ?: return@launch

            val clinics = dao.observeClinics().first()
            _nearbyClinic.value = ClinicGeoRadar.findNearestClinic(bestLoc.latitude, bestLoc.longitude, clinics)
            GeistNotificationScheduler.checkAndPostClinicArrivalPrompt(context.applicationContext, dao)
        }
    }

    fun saveClinicPlaybook(
        clinicId: String,
        doorCodes: String,
        parkingNote: String,
        providerPrefs: String,
        wifiInfo: String,
        lunchSpot: String,
        notes: String,
    ) {
        if (clinicId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertClinicPlaybook(
                ClinicPlaybookEntity(
                    clinicId = clinicId,
                    doorCodes = doorCodes.trim(),
                    parkingNote = parkingNote.trim(),
                    providerPrefs = providerPrefs.trim(),
                    wifiInfo = wifiInfo.trim(),
                    lunchSpot = lunchSpot.trim(),
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun saveCredential(
        id: String? = null,
        title: String,
        category: String,
        credentialNumber: String,
        expirationDateIso: String,
        ceuEarned: Double,
        ceuTarget: Double,
        referenceUrl: String,
        notes: String,
    ) {
        if (title.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertCredential(
                CredentialEntity(
                    id = id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    title = title.trim(),
                    category = category.ifBlank { "Clinical" },
                    credentialNumber = credentialNumber.trim(),
                    expirationDateIso = expirationDateIso.trim(),
                    ceuEarned = ceuEarned.coerceAtLeast(0.0),
                    ceuTarget = ceuTarget.coerceAtLeast(0.0),
                    referenceUrl = referenceUrl.trim(),
                    notes = notes.trim(),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun deleteCredential(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteCredential(id)
            scheduleAutoDriveBackup()
        }
    }

    fun saveCommissionerLog(
        id: String? = null,
        unitName: String,
        contactDateIso: String,
        touchpointType: String,
        healthStatus: String,
        notes: String,
    ) {
        if (unitName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertCommissionerLog(
                CommissionerLogEntity(
                    id = id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    unitName = unitName.trim(),
                    contactDateIso = contactDateIso.trim().ifBlank { LocalDate.now().toString() },
                    touchpointType = touchpointType.ifBlank { "Unit Visit" },
                    healthStatus = healthStatus.ifBlank { "Strong" },
                    notes = notes.trim(),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun deleteCommissionerLog(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteCommissionerLog(id)
            scheduleAutoDriveBackup()
        }
    }

    // =========================================================================
    // Module 8: Family Profiles, Shared Family Drive Sync & Lifetime Portability
    // =========================================================================

    private suspend fun resolvePrimaryDriveToken(): Pair<String, String>? {
        val appCtx = getApplication<Application>()
        val settings = dao.observeSettings().first().associate { it.key to it.value }
        val defaultEmail = settings["defaultGoogleAccountEmail"].orEmpty().ifBlank { DEFAULT_GOOGLE_ACCOUNT_EMAIL }
        val driveAccounts = dao.getAllGoogleAccounts()
            .filter { it.syncDrive && it.source == "oauth" && it.accessToken.isNotBlank() }
            .sortedByDescending { it.email.equals(defaultEmail, ignoreCase = true) }
        val chosen = driveAccounts.firstOrNull() ?: return null
        val clientId = settings["googleOAuthClientId"].orEmpty()
        val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, chosen, appCtx) ?: return null
        return fresh.email to fresh.accessToken
    }

    fun runNewPhoneAutoRestoreNow(onMessage: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val pair = resolvePrimaryDriveToken()
            if (pair == null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onMessage("Connect Geisty3@gmail.com (or a Google Drive account) in Google Accounts Hub first.")
                }
                return@launch
            }
            val (email, token) = pair
            val activeProfile = uiState.value.settings["activeFamilyProfile"].orEmpty().ifBlank { "you" }
            val filename = if (activeProfile.equals("you", ignoreCase = true)) {
                GoogleWorkspaceRestClient.SYNC_FILENAME
            } else {
                GoogleWorkspaceRestClient.FAMILY_SYNC_FILENAME
            }
            GoogleWorkspaceRestClient.downloadNamedJsonFromDrive(token, filename).fold(
                onSuccess = { json ->
                    val count = GoogleDeviceBridge.importUniversalSyncJson(dao, json)
                    dao.upsertSetting(SettingEntity("autoRestoredFromDriveOnce", "true"))
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage("Restored $count records from $email ($filename)!")
                    }
                },
                onFailure = { err ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage(err.message ?: "No cloud backup file found yet on $email.")
                    }
                },
            )
        }
    }

    fun pushFamilySharedDriveNow(onMessage: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val pair = resolvePrimaryDriveToken()
            if (pair == null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onMessage("Connect a Google Drive account in Google Hub first.")
                }
                return@launch
            }
            val (email, token) = pair
            val payload = GoogleDeviceBridge.exportFamilySharedSyncJson(uiState.value)
            GoogleWorkspaceRestClient.uploadNamedJsonToDrive(
                token,
                GoogleWorkspaceRestClient.FAMILY_SYNC_FILENAME,
                payload,
            ).fold(
                onSuccess = {
                    val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage("Pushed Shared Family Board to $email Drive ($stamp) — private vault excluded!")
                    }
                },
                onFailure = { err ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage(err.message ?: "Shared Family Drive upload failed.")
                    }
                },
            )
        }
    }

    fun pullFamilySharedDriveNow(onMessage: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val pair = resolvePrimaryDriveToken()
            if (pair == null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onMessage("Connect a Google Drive account in Google Hub first.")
                }
                return@launch
            }
            val (email, token) = pair
            GoogleWorkspaceRestClient.downloadNamedJsonFromDrive(
                token,
                GoogleWorkspaceRestClient.FAMILY_SYNC_FILENAME,
            ).fold(
                onSuccess = { json ->
                    val count = GoogleDeviceBridge.importUniversalSyncJson(dao, json)
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage("Pulled & merged $count Shared Family records from $email Drive!")
                    }
                },
                onFailure = { err ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage(err.message ?: "No Shared Family file found yet on $email Drive.")
                    }
                },
            )
        }
    }

    fun exportPortableBackupToUri(
        context: Context,
        uri: Uri,
        familyOnly: Boolean,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val payload = if (familyOnly) {
                    GoogleDeviceBridge.exportFamilySharedSyncJson(uiState.value)
                } else {
                    GoogleDeviceBridge.exportUniversalSyncJson(uiState.value)
                }
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Could not write backup file.")
            }.fold(
                onSuccess = {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage(
                            if (familyOnly) "Saved Family-Safe .geistfamily.json file!"
                            else "Saved Full Lifetime .geistbackup.json file!"
                        )
                    }
                },
                onFailure = { err ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage(err.message ?: "Backup export failed.")
                    }
                },
            )
        }
    }

    fun importPortableBackupFromUri(
        context: Context,
        uri: Uri,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Could not read selected backup file.")
                GoogleDeviceBridge.importUniversalSyncJson(dao, json)
            }.fold(
                onSuccess = { count ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage("Imported & merged $count records from portable backup!")
                    }
                },
                onFailure = { err ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage(err.message ?: "Portable backup import failed.")
                    }
                },
            )
        }
    }

    fun restoreSelectiveBackupSections(
        rawBackupJson: String,
        selectedSections: Set<String>,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val filtered = com.geist.commandcenter.data.VersionedBackupDiffRestoreEngine.filterBackupJsonBySections(
                    rawBackupJson = rawBackupJson,
                    selectedSections = selectedSections,
                )
                GoogleDeviceBridge.importUniversalSyncJson(dao, filtered)
            }.fold(
                onSuccess = { count ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage("Selectively restored $count records across ${selectedSections.size} chosen section(s)!")
                    }
                },
                onFailure = { err ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage(err.message ?: "Selective backup restore failed.")
                    }
                },
            )
        }
    }

    // =========================================================================
    // Module 9: Pixel Watch 4 Live Bluetooth Sync & Watch APK Beamer
    // =========================================================================

    fun startAutoWatchSyncObserver() {
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                uiState,
                _weatherReport,
                _googleHubState,
            ) { state, weather, gHub ->
                Triple(state, weather, gHub)
            }.collect { (state, weather, gHub) ->
                if (!state.isReady) return@collect
                delay(750L)
                runCatching {
                    val appCtx = getApplication<Application>()
                    val nodes = com.geist.commandcenter.wear.PhoneWearTransport.listConnectedWatchNodes(appCtx)
                    val weatherLine = weather?.let {
                        "${it.homeWeather.tempFahrenheit}°F ${it.homeWeather.conditionLabel}"
                    }.orEmpty()
                    val todayIso = LocalDate.now().toString()
                    val nextEv = gHub.unifiedEvents
                        .filter { it.dateIso >= todayIso }
                        .minByOrNull { it.startMillis }
                    com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbNow(
                        context = appCtx,
                        weatherSummaryOverride = weatherLine,
                        nextCalendarEventTitleOverride = nextEv?.title.orEmpty(),
                        nextCalendarEventTimeOverride = nextEv?.let { "${it.dateIso} · ${it.timeLabel}" }.orEmpty(),
                    )
                    val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                    _watchState.value = _watchState.value.copy(
                        connectedNodes = nodes,
                        lastSyncMessage = if (nodes.isNotEmpty()) {
                            "Synced to ${nodes.joinToString { it.displayName }} at $stamp"
                        } else {
                            "Watch snapshot ready ($stamp) · syncs automatically when connected"
                        },
                    )
                }
            }
        }
    }

    fun syncPixelWatchNow() {
        viewModelScope.launch(Dispatchers.IO) {
            _watchState.value = _watchState.value.copy(syncing = true)
            runCatching {
                val appCtx = getApplication<Application>()
                val nodes = com.geist.commandcenter.wear.PhoneWearTransport.listConnectedWatchNodes(appCtx)
                val weatherLine = _weatherReport.value?.let {
                    "${it.homeWeather.tempFahrenheit}°F ${it.homeWeather.conditionLabel}"
                }.orEmpty()
                val todayIso = LocalDate.now().toString()
                val nextEv = _googleHubState.value.unifiedEvents
                    .filter { it.dateIso >= todayIso }
                    .minByOrNull { it.startMillis }
                val deliveredCount = com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbNow(
                    context = appCtx,
                    weatherSummaryOverride = weatherLine,
                    nextCalendarEventTitleOverride = nextEv?.title.orEmpty(),
                    nextCalendarEventTimeOverride = nextEv?.let { "${it.dateIso} · ${it.timeLabel}" }.orEmpty(),
                )
                val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                _watchState.value = _watchState.value.copy(
                    connectedNodes = nodes,
                    syncing = false,
                    lastSyncMessage = if (deliveredCount > 0) {
                        "Pushed live Command Center state to ${nodes.joinToString { it.displayName }} ($stamp)"
                    } else {
                        "Queued Watch snapshot ($stamp) — delivers as soon as Pixel Watch 4 connects"
                    },
                )
            }.onFailure { err ->
                _watchState.value = _watchState.value.copy(
                    syncing = false,
                    lastSyncMessage = err.message ?: "Watch sync check completed.",
                )
            }
        }
    }

    fun downloadAndShareWatchApk(context: Context, stageOnlyForWristOta: Boolean = false) {
        if (_watchState.value.downloadingWatchApk) return
        viewModelScope.launch(Dispatchers.IO) {
            _watchState.value = _watchState.value.copy(
                downloadingWatchApk = true,
                downloadProgress = 5,
                lastSyncMessage = if (stageOnlyForWristOta) {
                    "Staging latest Pixel Watch 4 OTA APK on local Wi-Fi Relay…"
                } else {
                    "Fetching Pixel Watch 4 APK from GitHub Release…"
                },
            )
            val repo = uiState.value.settings["updateRepoSlug"].orEmpty().ifBlank {
                "geisty3-design/geist-command-center-android"
            }
            val checkedInfo = _updateState.value.latestInfo
                ?: AppUpdater.checkLatestRelease(repo, BuildConfig.VERSION_NAME).getOrNull()
            val resolvedVersion = checkedInfo?.versionClean?.ifBlank { BuildConfig.VERSION_NAME }
                ?: BuildConfig.VERSION_NAME
            val watchUrl = checkedInfo?.watchApkDownloadUrl?.takeIf { it.isNotBlank() }
                ?: "https://github.com/$repo/releases/latest/download/Watch-GeistCommandCenter-PixelWatch4.apk"

            AppUpdater.downloadApkToCache(
                context = context.applicationContext,
                downloadUrl = watchUrl,
                onProgress = { pct ->
                    _watchState.value = _watchState.value.copy(downloadProgress = pct)
                },
                targetFilename = "Watch-GeistCommandCenter-PixelWatch4.apk",
            ).fold(
                onSuccess = { file ->
                    com.geist.commandcenter.wear.PhoneWatchSyncManager.markStagedWatchOtaVersion(resolvedVersion)
                    com.geist.commandcenter.wear.PhoneWatchSyncManager.startLanSyncServerIfNeeded(context.applicationContext)
                    _watchState.value = _watchState.value.copy(
                        downloadingWatchApk = false,
                        downloadProgress = 100,
                        lastSyncMessage = if (stageOnlyForWristOta) {
                            "✓ Staged Watch v$resolvedVersion on Wi-Fi Relay! On Pixel Watch 4 open Clinics & Sync → Check OTA → Update."
                        } else {
                            "Pixel Watch 4 APK downloaded & staged on Wi-Fi Relay — pick Wear Installer 2 or Bugjaeger for first install!"
                        },
                    )
                    if (!stageOnlyForWristOta) {
                        kotlinx.coroutines.withContext(Dispatchers.Main) {
                            AppUpdater.shareWatchApkToInstaller(context, file)
                        }
                    }
                },
                onFailure = { err ->
                    _watchState.value = _watchState.value.copy(
                        downloadingWatchApk = false,
                        downloadProgress = 0,
                        lastSyncMessage = err.message ?: "Could not download Watch APK — check internet connection.",
                    )
                },
            )
        }
    }

    // =========================================================================
    // Module 10: Reversible Swipe-to-Delete with Floating Undo Toast
    // =========================================================================

    private fun registerUndo(message: String, restoreBlock: suspend () -> Unit) {
        undoTimerJob?.cancel()
        pendingUndoAction = restoreBlock
        _undoMessage.value = message
        undoTimerJob = viewModelScope.launch {
            delay(6_000L)
            _undoMessage.value = null
            pendingUndoAction = null
        }
    }

    fun triggerUndo() {
        val action = pendingUndoAction ?: return
        undoTimerJob?.cancel()
        _undoMessage.value = null
        pendingUndoAction = null
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { action() }
            scheduleAutoDriveBackup()
        }
    }

    fun deleteMbSessionWithUndo(session: MbSessionEntity) {
        deleteMbSession(session.id)
        registerUndo("Removed ${session.scoutName} session") {
            dao.upsertMbSession(session)
            if (isAutoCalendarSyncEnabled()) {
                syncMbSessionToGoogleCalendar(getApplication(), session, openFallback = false)
            }
        }
    }

    fun deleteShiftWithUndo(shift: ShiftEntity, clinicLabel: String) {
        deleteShift(shift.id)
        registerUndo("Removed $clinicLabel shift") {
            dao.upsertShift(shift)
            if (isAutoCalendarSyncEnabled()) {
                syncShiftToGoogleCalendar(getApplication(), shift, openFallback = false)
            }
        }
    }

    fun deleteFamilyItemWithUndo(item: FamilyItemEntity) {
        deleteFamilyItem(item.id)
        registerUndo("Removed \"${item.title.take(24)}\"") {
            dao.upsertFamilyItem(item)
        }
    }

    fun deleteTimeEntryWithUndo(entry: TimeEntryEntity, clinicLabel: String) {
        deleteTimeEntry(entry.id)
        registerUndo("Removed $clinicLabel time log") {
            dao.upsertTimeEntry(entry)
            syncWidgetAndClockNotificationInternal(dao.getActiveTimeEntry())
        }
    }

    fun deleteJournalEntryWithUndo(entry: JournalEntryEntity) {
        deleteJournalEntry(entry.id)
        registerUndo("Removed ${entry.mode} reflection (${entry.entryDateIso})") {
            dao.upsertJournalEntry(entry)
        }
    }

    // =========================================================================
    // Module 11: Wave 8 (v3.3.0) — Split/Float Shifts, 9.5h Clock Guardrail,
    // Blue Card Follow-Up Touch & Scouting Volunteer Tax Mileage
    // =========================================================================

    fun logSplitFloatShift(
        dateIso: String,
        eval: com.geist.commandcenter.data.SplitFloatRouteEvaluation,
        startTime: String,
        endTime: String,
        bufferMinutes: Int,
        vehicleId: String,
        applyImmediately: Boolean,
        extraNotes: String = "",
    ) {
        val cleanStart = startTime.ifBlank { "08:00" }
        val cleanEnd = endTime.ifBlank { "16:30" }
        val cleanBuf = bufferMinutes.coerceIn(0, 120)
        val leaveBy = CommuteMath.computeLeaveBy24(cleanStart, eval.clinicA.estDriveMinutes, cleanBuf)
        val fullNotes = com.geist.commandcenter.data.SplitFloatDayCalculator.buildShiftNotes(eval, extraNotes)
        val created = ShiftEntity(
            id = UUID.randomUUID().toString(),
            dateIso = dateIso,
            clinicId = eval.clinicA.id,
            startTime = cleanStart,
            endTime = cleanEnd,
            bufferMinutes = cleanBuf,
            vehicleId = vehicleId.ifBlank { "kia-2023" },
            roundTripMiles = eval.totalCarMiles,
            leaveBy = leaveBy,
            mileageApplied = applyImmediately,
            notes = fullNotes,
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertShift(created)
            markShiftCreatedFromHereInternal(created.id)
            if (applyImmediately) {
                val veh = dao.getVehicleById(created.vehicleId)
                if (veh != null) {
                    dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(eval.totalCarMiles).toInt()))
                }
            }
            val appCtx = getApplication<Application>()
            if (isAutoCalendarSyncEnabled()) {
                syncShiftToGoogleCalendar(appCtx, created, openFallback = false)
            }
            GeistNotificationScheduler.refreshSmartAlarms(
                context = appCtx,
                shifts = dao.observeShifts().first(),
                clinics = dao.observeClinics().first(),
                journalEntries = dao.observeJournalEntries().first(),
                settings = dao.observeSettings().first().associate { it.key to it.value },
            )
            scheduleAutoDriveBackup()
        }
    }

    fun backdateActiveClockOut(
        entryId: String,
        endTime24: String,
        breakMinutes: Int,
        notesOverride: String? = null,
        alsoApplyClinicMileage: Boolean = true,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val entry = dao.getTimeEntryById(entryId) ?: return@launch
            if (!entry.isActive) return@launch
            val cleanIn = entry.clockInTime.ifBlank { "08:00" }
            val cleanOut = endTime24.trim().ifBlank { "16:30" }
            val inEpoch = if (entry.clockInEpochMs > 0L) {
                entry.clockInEpochMs
            } else {
                TimeClockMath.parseDateAndHhMmToEpochMs(entry.dateIso, cleanIn)
            }
            var outEpoch = TimeClockMath.parseDateAndHhMmToEpochMs(entry.dateIso, cleanOut)
            if (outEpoch <= inEpoch) {
                outEpoch += 24L * 3600_000L
            }
            val completed = entry.copy(
                clockOutTime = cleanOut,
                clockOutEpochMs = outEpoch,
                breakMinutes = breakMinutes.coerceAtLeast(0),
                breakStartEpochMs = 0L,
                notes = notesOverride?.trim()?.takeIf { it.isNotEmpty() } ?: entry.notes,
            )
            dao.upsertTimeEntry(completed)
            syncWidgetAndClockNotificationInternal(null)

            if (alsoApplyClinicMileage && completed.clinicId != "admin") {
                val allShifts = dao.observeShifts().first()
                val existingShift = allShifts.firstOrNull {
                    it.dateIso == completed.dateIso && it.clinicId == completed.clinicId
                }
                val clinics = dao.observeClinics().first()
                val clinic = clinics.firstOrNull { it.id == completed.clinicId }
                val settings = dao.observeSettings().first().associate { it.key to it.value }
                val vehicleId = settings["activeVehicleId"].orEmpty().ifBlank { "kia-2023" }

                if (existingShift != null) {
                    if (!existingShift.mileageApplied) {
                        val veh = dao.getVehicleById(existingShift.vehicleId)
                        if (veh != null) {
                            dao.updateVehicle(
                                veh.copy(odometer = veh.odometer + Math.round(existingShift.roundTripMiles).toInt())
                            )
                        }
                        dao.upsertShift(existingShift.copy(mileageApplied = true))
                    }
                } else if (clinic != null) {
                    val rt = CommuteMath.roundTripMiles(clinic.oneWayMiles)
                    val leaveBy = CommuteMath.computeLeaveBy24(completed.clockInTime, clinic.estDriveMinutes, 15)
                    val veh = dao.getVehicleById(vehicleId)
                    if (veh != null) {
                        dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(rt).toInt()))
                    }
                    val autoId = UUID.randomUUID().toString()
                    dao.upsertShift(
                        ShiftEntity(
                            id = autoId,
                            dateIso = completed.dateIso,
                            clinicId = clinic.id,
                            startTime = completed.clockInTime,
                            endTime = completed.clockOutTime,
                            bufferMinutes = 15,
                            vehicleId = vehicleId,
                            roundTripMiles = rt,
                            leaveBy = leaveBy,
                            mileageApplied = true,
                            notes = "Backdated Clock-Out via 9.5h Guardrail",
                        )
                    )
                    markShiftCreatedFromHereInternal(autoId)
                }
            }
            scheduleAutoDriveBackup()
        }
    }

    fun snoozeForgotClockOutAlert(entryId: String) {
        saveSetting("snoozedClockGuardrailEntryId", entryId)
    }

    fun touchScoutFollowUpToday(progress: ScoutProgressEntity, appendNote: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val updatedNotes = if (appendNote.isBlank()) {
                progress.notes
            } else if (progress.notes.isBlank()) {
                appendNote.trim()
            } else {
                "${progress.notes} · ${appendNote.trim()}"
            }
            dao.upsertScoutProgress(
                progress.copy(
                    notes = updatedNotes,
                    updatedAt = System.currentTimeMillis(),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun logScoutingTaxTrip(
        dateIso: String,
        purpose: String,
        category: String,
        destination: String,
        roundTripMiles: Double,
        vehicleId: String,
        applyToOdometer: Boolean,
        notes: String,
    ) {
        if (roundTripMiles <= 0.0 || purpose.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val existing = com.geist.commandcenter.data.ScoutingVolunteerTaxMileageEngine
                .parseTrips(settingsMap["scoutingTaxTripsJson"])
            val cleanVehId = vehicleId.ifBlank { "kia-2023" }
            val created = com.geist.commandcenter.data.ScoutingTaxTrip(
                id = UUID.randomUUID().toString(),
                dateIso = dateIso.ifBlank { LocalDate.now().toString() },
                purpose = purpose.trim(),
                category = category.ifBlank { "Commissioner" },
                destination = destination.trim(),
                roundTripMiles = Math.round(roundTripMiles * 10.0) / 10.0,
                vehicleId = cleanVehId,
                odometerApplied = applyToOdometer,
                notes = notes.trim(),
            )
            dao.upsertSetting(
                SettingEntity(
                    "scoutingTaxTripsJson",
                    com.geist.commandcenter.data.ScoutingVolunteerTaxMileageEngine.encodeTrips(listOf(created) + existing),
                )
            )
            if (applyToOdometer) {
                val veh = dao.getVehicleById(cleanVehId)
                if (veh != null) {
                    dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(created.roundTripMiles).toInt()))
                }
            }
            scheduleAutoDriveBackup()
        }
    }

    fun deleteScoutingTaxTrip(tripId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val existing = com.geist.commandcenter.data.ScoutingVolunteerTaxMileageEngine
                .parseTrips(settingsMap["scoutingTaxTripsJson"])
            val target = existing.firstOrNull { it.id == tripId } ?: return@launch
            if (target.odometerApplied && target.vehicleId.isNotBlank()) {
                val veh = dao.getVehicleById(target.vehicleId)
                if (veh != null && veh.odometer > 0) {
                    val backout = Math.round(target.roundTripMiles).toInt()
                    dao.updateVehicle(veh.copy(odometer = (veh.odometer - backout).coerceAtLeast(0)))
                }
            }
            dao.upsertSetting(
                SettingEntity(
                    "scoutingTaxTripsJson",
                    com.geist.commandcenter.data.ScoutingVolunteerTaxMileageEngine.encodeTrips(
                        existing.filterNot { it.id == tripId }
                    ),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    // =========================================================================
    // Module 12: Wave 9 (v3.4.0) — Dreambeans by Google Labs & Pixel Journal Bridge
    // =========================================================================

    fun receiveIncomingShare(
        subject: String?,
        rawText: String?,
        htmlText: String? = null,
        referrerPackageOrHost: String? = null,
    ) {
        val draft = com.geist.commandcenter.data.DreambeansPixelJournalBridge.classifyIncomingShare(
            subject = subject,
            rawText = rawText,
            htmlText = htmlText,
            referrerPackageOrHost = referrerPackageOrHost,
        ) ?: return
        _incomingShareDraft.value = draft
    }

    fun dismissIncomingShare() {
        _incomingShareDraft.value = null
    }

    fun saveDreambeansIdea(
        title: String,
        body: String,
        source: String = "Dreambeans",
        categoryTag: String = "Anchor",
        dateIso: String = LocalDate.now().toString(),
    ) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isBlank() && cleanBody.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val existing = com.geist.commandcenter.data.DreambeansPixelJournalBridge
                .parseShelfJson(settingsMap[com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON])
            val created = com.geist.commandcenter.data.DreambeansIdeaItem(
                id = UUID.randomUUID().toString(),
                dateIso = dateIso.ifBlank { LocalDate.now().toString() },
                title = cleanTitle.ifBlank { "$source Idea" },
                body = cleanBody,
                source = source.ifBlank { "Dreambeans" },
                categoryTag = categoryTag.ifBlank { "Anchor" },
            )
            dao.upsertSetting(
                SettingEntity(
                    com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON,
                    com.geist.commandcenter.data.DreambeansPixelJournalBridge.encodeShelfJson(listOf(created) + existing),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun deleteDreambeansIdea(ideaId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val existing = com.geist.commandcenter.data.DreambeansPixelJournalBridge
                .parseShelfJson(settingsMap[com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON])
            dao.upsertSetting(
                SettingEntity(
                    com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON,
                    com.geist.commandcenter.data.DreambeansPixelJournalBridge.encodeShelfJson(
                        existing.filterNot { it.id == ideaId }
                    ),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun routeSharedOrShelfTextToAnchor(
        title: String,
        body: String,
        source: String,
        dateIso: String = LocalDate.now().toString(),
        mode: String = "morning",
        promptSlot: Int = 5, // Default: Morning Prompt 5 "What am I looking forward to today?"
        markShelfItemId: String? = null,
        alsoSaveToShelf: Boolean = false,
        navigateToJournal: Boolean = true,
    ) {
        val snippet = buildString {
            append("[$source")
            if (title.isNotBlank() && !body.startsWith(title)) append(" · ${title.trim()}")
            append("] ")
            append(body.trim().ifBlank { title.trim() })
        }.trim()
        if (snippet.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getJournalEntry(dateIso, mode)
            fun appendClean(cur: String, add: String): String =
                if (cur.isBlank()) add else if (cur.contains(add)) cur else "$cur\n\n$add"

            val base = existing ?: JournalEntryEntity(
                id = UUID.randomUUID().toString(),
                entryDateIso = dateIso,
                mode = mode,
                prompt1 = "",
                prompt2 = "",
                prompt3 = "",
                prompt4 = "",
                prompt5 = "",
                updatedAt = System.currentTimeMillis(),
            )
            val updated = when (promptSlot) {
                1 -> base.copy(prompt1 = appendClean(base.prompt1, snippet), updatedAt = System.currentTimeMillis())
                2 -> base.copy(prompt2 = appendClean(base.prompt2, snippet), updatedAt = System.currentTimeMillis())
                3 -> base.copy(prompt3 = appendClean(base.prompt3, snippet), updatedAt = System.currentTimeMillis())
                4 -> base.copy(prompt4 = appendClean(base.prompt4, snippet), updatedAt = System.currentTimeMillis())
                else -> base.copy(prompt5 = appendClean(base.prompt5, snippet), updatedAt = System.currentTimeMillis())
            }
            dao.upsertJournalEntry(updated)

            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val shelfList = com.geist.commandcenter.data.DreambeansPixelJournalBridge
                .parseShelfJson(settingsMap[com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON])
                .toMutableList()

            if (markShelfItemId != null) {
                val next = shelfList.map {
                    if (it.id == markShelfItemId) it.copy(promotedToAnchor = true) else it
                }
                dao.upsertSetting(
                    SettingEntity(
                        com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON,
                        com.geist.commandcenter.data.DreambeansPixelJournalBridge.encodeShelfJson(next),
                    )
                )
            } else if (alsoSaveToShelf) {
                val item = com.geist.commandcenter.data.DreambeansIdeaItem(
                    id = UUID.randomUUID().toString(),
                    dateIso = dateIso,
                    title = title.trim().ifBlank { "$source Idea" },
                    body = body.trim(),
                    source = source,
                    categoryTag = "Anchor",
                    promotedToAnchor = true,
                )
                dao.upsertSetting(
                    SettingEntity(
                        com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON,
                        com.geist.commandcenter.data.DreambeansPixelJournalBridge.encodeShelfJson(listOf(item) + shelfList),
                    )
                )
            }

            if (navigateToJournal) {
                _requestedTab.value = "JOURNAL"
            }
            scheduleAutoDriveBackup()
        }
    }

    fun promoteDreambeansIdeaToFamilyHub(
        idea: com.geist.commandcenter.data.DreambeansIdeaItem,
        lane: String = "alyssa",
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFamilyItem(
                FamilyItemEntity(
                    id = UUID.randomUUID().toString(),
                    lane = lane.ifBlank { "alyssa" },
                    title = idea.title.ifBlank { "${idea.source} Plan" },
                    subtag = idea.source,
                    dueDateIso = "",
                    completed = false,
                    notes = idea.body,
                    createdAt = System.currentTimeMillis(),
                )
            )
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val updatedShelf = com.geist.commandcenter.data.DreambeansPixelJournalBridge
                .parseShelfJson(settingsMap[com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON])
                .map { if (it.id == idea.id) it.copy(promotedToFamily = true) else it }
            dao.upsertSetting(
                SettingEntity(
                    com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON,
                    com.geist.commandcenter.data.DreambeansPixelJournalBridge.encodeShelfJson(updatedShelf),
                )
            )
            scheduleAutoDriveBackup()
        }
    }

    fun importPixelJournalFromUri(
        context: Context,
        uri: Uri,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase(java.util.Locale.US)
                val uriStr = uri.toString().lowercase(java.util.Locale.US)
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read selected file.")

                // ZIP magic header PK\x03\x04 (0x50, 0x4B)
                val isZip = (rawBytes.size >= 4 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()) ||
                    mime.contains("zip") ||
                    uriStr.endsWith(".zip")

                val parsedEntries = if (isZip) {
                    com.geist.commandcenter.data.DreambeansPixelJournalBridge.parsePixelJournalZipBytes(rawBytes)
                } else {
                    val single = com.geist.commandcenter.data.DreambeansPixelJournalBridge.parseSingleHtmlOrTextEntry(
                        fileName = uri.lastPathSegment ?: "pixel-journal-entry.html",
                        rawContent = rawBytes.toString(Charsets.UTF_8),
                    )
                    listOfNotNull(single)
                }

                if (parsedEntries.isEmpty()) {
                    throw IllegalStateException("No readable Pixel Journal HTML/text entries found in that file.")
                }

                val nowMs = System.currentTimeMillis()
                parsedEntries.forEach { imported ->
                    val existing = dao.getJournalEntry(imported.dateIso, imported.mode)
                    val merged = com.geist.commandcenter.data.DreambeansPixelJournalBridge.mergeImportedIntoExisting(
                        existing = existing,
                        imported = imported,
                        newId = UUID.randomUUID().toString(),
                        nowMs = nowMs,
                    )
                    dao.upsertJournalEntry(merged)
                }
                scheduleAutoDriveBackup()
                parsedEntries.size
            }.fold(
                onSuccess = { count ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage("Imported $count Pixel Journal ${if (count == 1) "entry" else "entries"} into your Anchor Journal!")
                    }
                },
                onFailure = { err ->
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onMessage(err.message ?: "Could not import Pixel Journal archive.")
                    }
                },
            )
        }
    }

    // =========================================================================
    // Wave 10.2 (v3.5.0): "Drive-Home Brain Dump" Smart Router Atomic Executor
    // =========================================================================

    fun applyRoutedBrainDumpActions(
        actions: List<com.geist.commandcenter.data.RoutedBrainDumpAction>,
        dateIso: String = LocalDate.now().toString(),
        onComplete: ((Int) -> Unit)? = null,
    ) {
        if (actions.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val nowMs = System.currentTimeMillis()
            val playbooksMap = dao.observeClinicPlaybooks().first().associateBy { it.clinicId }.toMutableMap()
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val shelfList = com.geist.commandcenter.data.DreambeansPixelJournalBridge
                .parseShelfJson(settingsMap[com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON])
                .toMutableList()
            var shelfDirty = false

            fun appendLineClean(cur: String, add: String): String {
                val trimmedAdd = add.trim()
                if (trimmedAdd.isBlank()) return cur
                return if (cur.isBlank()) trimmedAdd else if (cur.contains(trimmedAdd)) cur else "$cur\n$trimmedAdd"
            }

            for (act in actions) {
                when (act.kind) {
                    com.geist.commandcenter.data.RoutedActionKind.CLINIC_PLAYBOOK -> {
                        val cid = act.targetKey.ifBlank { "exeter" }
                        val existingPb = playbooksMap[cid] ?: ClinicPlaybookEntity(
                            clinicId = cid,
                            doorCodes = "",
                            parkingNote = "",
                            providerPrefs = "",
                            wifiInfo = "",
                            lunchSpot = "",
                            notes = "",
                            updatedAt = nowMs,
                        )
                        val updatedPb = when (act.secondaryField) {
                            "doorCodes" -> existingPb.copy(doorCodes = appendLineClean(existingPb.doorCodes, act.detailText), updatedAt = nowMs)
                            "parkingNote" -> existingPb.copy(parkingNote = appendLineClean(existingPb.parkingNote, act.detailText), updatedAt = nowMs)
                            "wifiInfo" -> existingPb.copy(wifiInfo = appendLineClean(existingPb.wifiInfo, act.detailText), updatedAt = nowMs)
                            "lunchSpot" -> existingPb.copy(lunchSpot = appendLineClean(existingPb.lunchSpot, act.detailText), updatedAt = nowMs)
                            "providerPrefs" -> existingPb.copy(providerPrefs = appendLineClean(existingPb.providerPrefs, act.detailText), updatedAt = nowMs)
                            else -> existingPb.copy(notes = appendLineClean(existingPb.notes, act.detailText), updatedAt = nowMs)
                        }
                        playbooksMap[cid] = updatedPb
                        dao.upsertClinicPlaybook(updatedPb)
                    }

                    com.geist.commandcenter.data.RoutedActionKind.FAMILY_ITEM -> {
                        dao.upsertFamilyItem(
                            FamilyItemEntity(
                                id = UUID.randomUUID().toString(),
                                lane = act.targetKey.ifBlank { "alyssa" },
                                title = act.summaryTitle.ifBlank { act.detailText.take(72) },
                                subtag = "Brain Dump",
                                dueDateIso = "",
                                completed = false,
                                notes = if (act.detailText.length > act.summaryTitle.length) act.detailText else "",
                                createdAt = nowMs,
                            )
                        )
                    }

                    com.geist.commandcenter.data.RoutedActionKind.ANCHOR_PROMPT -> {
                        val parts = act.targetKey.split(":")
                        val mode = parts.getOrNull(0)?.takeIf { it == "morning" || it == "evening" } ?: "evening"
                        val slot = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 5) ?: 1
                        val existing = dao.getJournalEntry(dateIso, mode)
                        val base = existing ?: JournalEntryEntity(
                            id = UUID.randomUUID().toString(),
                            entryDateIso = dateIso,
                            mode = mode,
                            prompt1 = "",
                            prompt2 = "",
                            prompt3 = "",
                            prompt4 = "",
                            prompt5 = "",
                            updatedAt = nowMs,
                        )
                        val nextEntry = when (slot) {
                            1 -> base.copy(prompt1 = appendLineClean(base.prompt1, act.detailText), updatedAt = nowMs)
                            2 -> base.copy(prompt2 = appendLineClean(base.prompt2, act.detailText), updatedAt = nowMs)
                            3 -> base.copy(prompt3 = appendLineClean(base.prompt3, act.detailText), updatedAt = nowMs)
                            4 -> base.copy(prompt4 = appendLineClean(base.prompt4, act.detailText), updatedAt = nowMs)
                            else -> base.copy(prompt5 = appendLineClean(base.prompt5, act.detailText), updatedAt = nowMs)
                        }
                        dao.upsertJournalEntry(nextEntry)
                    }

                    com.geist.commandcenter.data.RoutedActionKind.SCOUTING_NOTE -> {
                        shelfList.add(
                            0,
                            com.geist.commandcenter.data.DreambeansIdeaItem(
                                id = UUID.randomUUID().toString(),
                                dateIso = dateIso,
                                title = act.summaryTitle.ifBlank { "Scouting Note" },
                                body = act.detailText,
                                source = "Brain Dump",
                                categoryTag = "Scouting",
                            )
                        )
                        shelfDirty = true
                    }
                }
            }

            if (shelfDirty) {
                dao.upsertSetting(
                    SettingEntity(
                        com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON,
                        com.geist.commandcenter.data.DreambeansPixelJournalBridge.encodeShelfJson(shelfList),
                    )
                )
            }
            scheduleAutoDriveBackup()
            if (onComplete != null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onComplete(actions.size)
                }
            }
        }
    }

    /**
     * v4.2.0: Conflict-free Two-Way Co-Captain Merge between Chad's Pixel and Alyssa's iPhone 15 Plus.
     * Merges Family Hub items, Corridor Errands, GPS Trips, Dual-Kia Odometers, shared Shifts,
     * and safe Youth Scouting records while keeping Anchor Journal & DreamBeans 100% private.
     */
    fun applyCoCaptainDeltaMerge(
        rawPayload: String,
        onResult: ((Boolean, String) -> Unit)? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val packet = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.decodeFromShareInput(rawPayload)
            if (packet == null) {
                if (onResult != null) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onResult(false, "Could not parse Co-Captain Sync link or JSON packet.")
                    }
                }
                return@launch
            }

            val curVehicles = dao.observeVehicles().first()
            val curFamily = dao.observeFamilyItems().first()
            val curShifts = dao.observeShifts().first()
            val curSettings = dao.observeSettings().first().associate { it.key to it.value }

            val report = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.mergePacket(
                incoming = packet,
                localVehicles = curVehicles,
                localFamilyItems = curFamily,
                localShifts = curShifts,
                localSettings = curSettings,
            )

            report.mergedFamilyItems.forEach { dao.upsertFamilyItem(it) }
            report.mergedShiftsToUpsert.forEach { dao.upsertShift(it) }

            dao.getVehicleById("kia-2023")?.let { v ->
                if (report.updatedKia2023Odometer > v.odometer) {
                    dao.updateVehicle(v.copy(odometer = report.updatedKia2023Odometer))
                }
            }
            dao.getVehicleById("kia-2016")?.let { v ->
                if (report.updatedKia2016Odometer > v.odometer) {
                    dao.updateVehicle(v.copy(odometer = report.updatedKia2016Odometer))
                }
            }

            dao.upsertSetting(
                SettingEntity(
                    com.geist.commandcenter.data.CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON,
                    com.geist.commandcenter.data.CorridorErrandRadarEngine.encodeErrandsJson(report.mergedCorridorErrands),
                )
            )
            dao.upsertSetting(
                SettingEntity(
                    com.geist.commandcenter.data.BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON,
                    com.geist.commandcenter.data.BluetoothGpsTripEngine.encodeTripsJson(report.mergedGpsTrips),
                )
            )
            for ((k, v) in report.mergedSafeSettings) {
                dao.upsertSetting(SettingEntity(k, v))
            }
            val stamp = "${LocalDate.now()} ${LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))}"
            dao.upsertSetting(
                SettingEntity(
                    com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SETTINGS_KEY_LAST_SYNC_STAMP,
                    "$stamp · ${report.summaryLine}",
                )
            )

            GeistCommandWidgetProvider.refreshAllWidgets(getApplication())
            com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbAsync(getApplication())
            scheduleAutoDriveBackup()

            if (onResult != null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onResult(true, report.summaryLine)
                }
            }
        }
    }

    /**
     * v4.2.0: Syncs a completed or partial live Merit Badge counseling session straight into ScoutProgress.
     */
    fun recordRunnerSessionToScoutProgress(
        record: com.geist.commandcenter.data.MbCounselingSessionRunRecord,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.observeScoutProgress().first()
            val statusStr = if (record.outcomeStatus == "BLUE_CARD_COMPLETE") "Blue Card Ready" else "Counseling"
            val nowMs = System.currentTimeMillis()
            val scouts = record.scoutsList().ifEmpty { listOf("Scout Session (${record.dateIso})") }
            for (rawEntry in scouts) {
                val scoutName = rawEntry.substringBefore("(").trim().ifBlank { rawEntry.trim() }
                val troop = if (rawEntry.contains("(")) {
                    rawEntry.substringAfter("(").substringBefore(")").trim()
                } else {
                    "Frontier District"
                }
                val match = existing.firstOrNull {
                    it.badgeId == record.badgeId && it.scoutName.equals(scoutName, ignoreCase = true)
                }
                val unionDone = ((match?.doneList().orEmpty()) + record.checkedList())
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString("||")
                val upserted = ScoutProgressEntity(
                    id = match?.id ?: UUID.randomUUID().toString(),
                    badgeId = record.badgeId,
                    scoutName = scoutName,
                    troop = match?.troop?.ifBlank { troop } ?: troop,
                    status = statusStr,
                    prereqsDonePipe = unionDone,
                    notes = listOfNotNull(
                        record.counselorNotes.takeIf { it.isNotBlank() },
                        "Session ${record.dateIso} (${record.format})",
                    ).joinToString(" · "),
                    updatedAt = nowMs,
                )
                dao.upsertScoutProgress(upserted)
            }
            scheduleAutoDriveBackup()
        }
    }

    // =========================================================================
    // v5.0.0 MAJOR FLAGSHIP UPGRADE:
    // 1. Zero-Tap Automatic Cloud Room Sync (Pixel <--> Alyssa's iPhone 15 Plus)
    // 2. Batch Monthly Clinic Rotation Painter Commit
    // 3. Family Season Schedule Batch Importer
    // 4. Eagle Scout Service Project Workbook Live Binder Sync
    // =========================================================================

    private suspend fun syncCoCaptainCloudRoomInternal(accessToken: String): String? {
        if (accessToken.isBlank()) return null
        val roomFile = com.geist.commandcenter.data.CoCaptainCloudRoomEngine.DRIVE_ROOM_FILENAME
        var mergedNote = "Cloud Room pushed"

        // Step 1: Pull & conflict-free merge any updates from Alyssa's iPhone 15 Plus
        GoogleWorkspaceRestClient.downloadNamedJsonFromDrive(accessToken, roomFile).onSuccess { remoteJson ->
            val incoming = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.decodeFromShareInput(remoteJson)
            if (incoming != null) {
                val curVehicles = dao.observeVehicles().first()
                val curFamily = dao.observeFamilyItems().first()
                val curShifts = dao.observeShifts().first()
                val curSettings = dao.observeSettings().first().associate { it.key to it.value }

                val report = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.mergePacket(
                    incoming = incoming,
                    localVehicles = curVehicles,
                    localFamilyItems = curFamily,
                    localShifts = curShifts,
                    localSettings = curSettings,
                )

                report.mergedFamilyItems.forEach { dao.upsertFamilyItem(it) }
                report.mergedShiftsToUpsert.forEach { dao.upsertShift(it) }

                dao.getVehicleById("kia-2023")?.let { v ->
                    if (report.updatedKia2023Odometer > v.odometer) {
                        dao.updateVehicle(v.copy(odometer = report.updatedKia2023Odometer))
                    }
                }
                dao.getVehicleById("kia-2016")?.let { v ->
                    if (report.updatedKia2016Odometer > v.odometer) {
                        dao.updateVehicle(v.copy(odometer = report.updatedKia2016Odometer))
                    }
                }

                dao.upsertSetting(
                    SettingEntity(
                        com.geist.commandcenter.data.CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON,
                        com.geist.commandcenter.data.CorridorErrandRadarEngine.encodeErrandsJson(report.mergedCorridorErrands),
                    )
                )
                dao.upsertSetting(
                    SettingEntity(
                        com.geist.commandcenter.data.BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON,
                        com.geist.commandcenter.data.BluetoothGpsTripEngine.encodeTripsJson(report.mergedGpsTrips),
                    )
                )
                for ((k, v) in report.mergedSafeSettings) {
                    dao.upsertSetting(SettingEntity(k, v))
                }
                mergedNote = report.summaryLine
            }
        }

        // Step 2: Build fresh unified Family-Safe Packet (privacy-locked: zero Journal/DreamBeans/PIN) & push
        val freshVehicles = dao.observeVehicles().first()
        val freshFamily = dao.observeFamilyItems().first()
        val freshShifts = dao.observeShifts().first()
        val freshSettings = dao.observeSettings().first().associate { it.key to it.value }
        val activeProfile = freshSettings["activeFamilyProfile"].orEmpty().ifBlank { "you" }
        val sender = if (activeProfile.equals("alyssa", ignoreCase = true)) "alyssa-iphone15plus" else "chad-pixel"
        val nowIso = "${LocalDate.now()} ${LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))}"

        val unifiedPacket = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.buildPacket(
            senderDevice = sender,
            exportedAtIso = nowIso,
            vehicles = freshVehicles,
            familyItems = freshFamily,
            shifts = freshShifts,
            settings = freshSettings,
            compactForUrlLink = false,
        )
        val encodedJson = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.encodePacketJson(unifiedPacket)
        val uploaded = GoogleWorkspaceRestClient.uploadNamedJsonToDrive(accessToken, roomFile, encodedJson)
        return if (uploaded.isSuccess) {
            val statusLine = "Synced at ${LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))} · $mergedNote"
            dao.upsertSetting(
                SettingEntity(
                    com.geist.commandcenter.data.CoCaptainCloudRoomEngine.SETTINGS_KEY_LAST_CLOUD_ROOM_STATUS,
                    statusLine,
                )
            )
            statusLine
        } else {
            null
        }
    }

    fun syncCoCaptainCloudRoomNow(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val settings = dao.observeSettings().first().associate { it.key to it.value }
            val defaultEmail = settings["defaultGoogleAccountEmail"].orEmpty().ifBlank { DEFAULT_GOOGLE_ACCOUNT_EMAIL }
            val driveAccounts = dao.getAllGoogleAccounts()
                .filter { it.syncDrive && it.source == "oauth" && it.accessToken.isNotBlank() }
                .sortedByDescending { it.email.equals(defaultEmail, ignoreCase = true) }

            if (driveAccounts.isEmpty()) {
                if (onResult != null) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onResult(false, "Connect Google Drive in the Cloud Sync Hub first so Pixel & Alyssa's iPhone share the live Co-Captain Room.")
                    }
                }
                return@launch
            }

            val clientId = settings["googleOAuthClientId"].orEmpty()
            val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, driveAccounts.first(), appCtx)
            val status = fresh?.let { syncCoCaptainCloudRoomInternal(it.accessToken) }
            GeistCommandWidgetProvider.refreshAllWidgets(appCtx)
            com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbAsync(appCtx)

            if (onResult != null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    if (status != null) onResult(true, status)
                    else onResult(false, "Could not reach Google Drive right now — local edits remain safely queued.")
                }
            }
        }
    }

    fun commitPaintedMonthRotation(
        yearMonthStr: String,
        dateToClinicId: Map<String, String>,
        startTime: String = "08:00",
        endTime: String = "16:30",
        bufferMinutes: Int = 15,
        vehicleId: String = "kia-2023",
        clearUnpaintedInMonth: Boolean = false,
        onDone: ((Int) -> Unit)? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val clinicMap = dao.observeClinics().first().associateBy { it.id }
            val allShifts = dao.observeShifts().first()
            val monthExisting = allShifts.filter { it.dateIso.startsWith(yearMonthStr) }.associateBy { it.dateIso }
            val autoSync = isAutoCalendarSyncEnabled()
            var savedCount = 0

            for ((dateIso, cid) in dateToClinicId) {
                if (!dateIso.startsWith(yearMonthStr) || cid.isBlank()) continue
                val clinic = clinicMap[cid] ?: continue
                val rt = CommuteMath.roundTripMiles(clinic.oneWayMiles)
                val leaveBy = CommuteMath.computeLeaveBy24(startTime, clinic.estDriveMinutes, bufferMinutes)
                val prev = monthExisting[dateIso]
                val shift = ShiftEntity(
                    id = prev?.id ?: UUID.randomUUID().toString(),
                    dateIso = dateIso,
                    clinicId = clinic.id,
                    startTime = prev?.startTime ?: startTime,
                    endTime = prev?.endTime ?: endTime,
                    bufferMinutes = prev?.bufferMinutes ?: bufferMinutes,
                    vehicleId = prev?.vehicleId ?: vehicleId,
                    roundTripMiles = rt,
                    leaveBy = leaveBy,
                    mileageApplied = prev?.mileageApplied ?: false,
                    notes = prev?.notes?.ifBlank { "Monthly Rotation Painter" } ?: "Monthly Rotation Painter",
                )
                dao.upsertShift(shift)
                markShiftCreatedFromHereInternal(shift.id)
                if (autoSync) {
                    syncShiftToGoogleCalendar(appCtx, shift, openFallback = false)
                }
                savedCount++
            }

            if (clearUnpaintedInMonth) {
                for ((dateIso, prev) in monthExisting) {
                    if (dateToClinicId[dateIso].isNullOrBlank()) {
                        dao.deleteShift(prev.id)
                    }
                }
            }

            GeistNotificationScheduler.refreshSmartAlarms(
                context = appCtx,
                shifts = dao.observeShifts().first(),
                clinics = dao.observeClinics().first(),
                journalEntries = dao.observeJournalEntries().first(),
                settings = dao.observeSettings().first().associate { it.key to it.value },
            )
            GeistCommandWidgetProvider.refreshAllWidgets(appCtx)
            com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbAsync(appCtx)
            scheduleAutoDriveBackup()

            if (onDone != null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onDone(savedCount)
                }
            }
        }
    }

    fun batchImportSeasonEvents(
        drafts: List<com.geist.commandcenter.data.ParsedSeasonEventDraft>,
        onDone: ((Int) -> Unit)? = null,
    ) {
        if (drafts.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.observeFamilyItems().first()
            var added = 0
            val now = System.currentTimeMillis()
            for ((idx, d) in drafts.withIndex()) {
                val dup = existing.any {
                    it.dueDateIso == d.dateIso &&
                        it.lane == d.lane &&
                        it.title.equals(d.title, ignoreCase = true)
                }
                if (!dup) {
                    dao.upsertFamilyItem(
                        FamilyItemEntity(
                            id = UUID.randomUUID().toString(),
                            lane = d.lane,
                            title = d.title,
                            subtag = d.subtag,
                            dueDateIso = d.dateIso,
                            completed = false,
                            notes = d.notes,
                            createdAt = now + idx,
                        )
                    )
                    added++
                }
            }
            GeistCommandWidgetProvider.refreshAllWidgets(getApplication())
            com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbAsync(getApplication())
            scheduleAutoDriveBackup()
            if (onDone != null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onDone(added)
                }
            }
        }
    }

    fun saveEagleProjectWorkbook(
        workbook: com.geist.commandcenter.data.EagleProjectWorkbookState,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val wbKey = com.geist.commandcenter.data.EagleProjectWorkbookEngine.settingsKeyFor(workbook.scoutKey)
            dao.upsertSetting(
                SettingEntity(
                    wbKey,
                    com.geist.commandcenter.data.EagleProjectWorkbookEngine.encodeWorkbookJson(workbook),
                )
            )
            // Keep Path to Eagle Readiness Binder 100% synchronized automatically!
            val binderKey = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.binderSettingKeyFor(workbook.scoutKey)
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val currentBinder = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.parseBinderPure(settingsMap[binderKey])
            val derivedPhase = when {
                workbook.finalCompletionSignOffDate.isNotBlank() -> 4
                workbook.workdayLogs.isNotEmpty() -> 3
                workbook.councilDistrictApprovalDate.isNotBlank() -> 2
                workbook.approvalsCompletedCount >= 1 || workbook.projectTitle.isNotBlank() -> 1
                else -> currentBinder.projectPhaseIndex
            }
            val syncedBinder = currentBinder.copy(
                projectTitle = workbook.projectTitle.ifBlank { currentBinder.projectTitle },
                projectHoursLogged = maxOf(workbook.grandTotalHours, currentBinder.projectHoursLogged),
                projectPhaseIndex = maxOf(derivedPhase, currentBinder.projectPhaseIndex),
            )
            dao.upsertSetting(
                SettingEntity(
                    binderKey,
                    com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.encodeBinderPure(syncedBinder),
                )
            )
            scheduleAutoDriveBackup()
        }
    }
}

private data class Tuple4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
private data class Tuple5<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)


