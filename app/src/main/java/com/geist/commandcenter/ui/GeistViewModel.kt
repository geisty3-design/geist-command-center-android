package com.geist.commandcenter.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geist.commandcenter.BuildConfig
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CouncilEventEntity
import com.geist.commandcenter.data.DowntimeGameEntity
import com.geist.commandcenter.data.FamilyItemEntity
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.JournalEntryEntity
import com.geist.commandcenter.data.MbSessionEntity
import com.geist.commandcenter.data.MeritBadgeEntity
import com.geist.commandcenter.data.PhillyTeamEntity
import com.geist.commandcenter.data.ScoutProgressEntity
import com.geist.commandcenter.data.SeedData
import com.geist.commandcenter.data.ServiceLogEntity
import com.geist.commandcenter.data.SettingEntity
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.VehicleEntity
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.network.AppUpdater
import com.geist.commandcenter.network.PhillyLiveSync
import com.geist.commandcenter.network.ReleaseUpdateInfo
import kotlinx.coroutines.Dispatchers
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

    init {
        viewModelScope.launch(Dispatchers.IO) {
            SeedData.populateIfEmpty(dao)
            seeded.value = true

            // Auto-sync live Philly scoreboard in background when online
            refreshPhillyScoresLive(silent = true)

            // Auto-check GitHub Releases on startup (defaults to geisty3-design/geist-command-center-android)
            val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
            val repo = settingsMap["updateRepoSlug"].orEmpty().ifBlank {
                "geisty3-design/geist-command-center-android"
            }
            if (repo.contains("/")) {
                checkForAppUpdate(repoSlug = repo, silent = true)
            }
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
        Tuple5(events, clinics, shifts, vehicles, logs)
    }

    private val corePart3 = combine(
        dao.observeFamilyItems(),
        dao.observeJournalEntries(),
        dao.observeDowntimeGames(),
        dao.observePhillyTeams(),
    ) { family, journal, games, teams ->
        Tuple4(family, journal, games, teams)
    }

    val uiState: StateFlow<GeistUiState> = combine(corePart1, corePart2, corePart3) { p1, p2, p3 ->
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

    // Module 1: Weekly Rhythm & Merit Badges — Hard Guardrail Enforcement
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
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertMbSession(
                MbSessionEntity(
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
            )
        }
        return BookingResult.Success("Booked $cleanScout on $dateIso at ${CommuteMath.formatTime12h(startTime)}.")
    }

    fun deleteMbSession(id: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteMbSession(id) }
    }

    fun addScoutProgress(badgeId: String, scoutName: String, troop: String, notes: String) {
        if (scoutName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertScoutProgress(
                ScoutProgressEntity(
                    id = UUID.randomUUID().toString(),
                    badgeId = badgeId,
                    scoutName = scoutName.trim(),
                    troop = troop.trim(),
                    status = "Counseling",
                    prereqsDonePipe = "",
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis(),
                )
            )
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
        }
    }

    fun updateScoutStatus(progress: ScoutProgressEntity, status: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertScoutProgress(progress.copy(status = status, updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteScoutProgress(id: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteScoutProgress(id) }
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
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertCouncilEvent(
                CouncilEventEntity(
                    id = UUID.randomUUID().toString(),
                    title = title.trim(),
                    dateIso = dateIso,
                    time = time,
                    location = location.trim(),
                    district = district,
                    roleTag = roleTag.trim(),
                    notes = notes.trim(),
                )
            )
        }
    }

    fun deleteCouncilEvent(id: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteCouncilEvent(id) }
    }

    // Module 2: Clinic & Commute Tracker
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
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertShift(
                ShiftEntity(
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
            )
            if (applyImmediately) {
                val veh = dao.getVehicleById(vehicleId)
                if (veh != null) {
                    dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(rt).toInt()))
                }
            }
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
        }
    }

    fun deleteShift(id: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteShift(id) }
    }

    fun updateVehicleOdometer(vehicle: VehicleEntity, newOdo: Int) {
        if (newOdo <= 0) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.updateVehicle(vehicle.copy(odometer = newOdo))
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
        }
    }

    // Module 3: Family, Sports & Support Hub
    fun addFamilyItem(lane: String, title: String, subtag: String, dueDateIso: String, notes: String) {
        if (title.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFamilyItem(
                FamilyItemEntity(
                    id = UUID.randomUUID().toString(),
                    lane = lane,
                    title = title.trim(),
                    subtag = subtag.trim(),
                    dueDateIso = dueDateIso.trim(),
                    completed = false,
                    notes = notes.trim(),
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
    }

    fun toggleFamilyItem(item: FamilyItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFamilyItem(item.copy(completed = !item.completed))
        }
    }

    fun deleteFamilyItem(id: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteFamilyItem(id) }
    }

    fun logDannyCatchUp(notes: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertSetting(SettingEntity("dannyLastContact", LocalDate.now().toString()))
            dao.upsertSetting(SettingEntity("dannyNotes", notes))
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
        }
    }

    fun deleteJournalEntry(id: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteJournalEntry(id) }
    }

    // Module 5: Downtime Locker
    fun updateDowntimeGame(game: DowntimeGameEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.upsertDowntimeGame(game) }
    }

    fun updatePhillyTeam(team: PhillyTeamEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.upsertPhillyTeam(team) }
    }
}

private data class Tuple4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
private data class Tuple5<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
