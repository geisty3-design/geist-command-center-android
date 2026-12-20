package com.geist.commandcenter.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GeistDao {
    // Settings
    @Query("SELECT * FROM app_settings")
    fun observeSettings(): Flow<List<SettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: SettingEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSettings(settings: List<SettingEntity>)

    // Merit Badges
    @Query("SELECT COUNT(*) FROM merit_badges")
    suspend fun countMeritBadges(): Int

    @Query("SELECT * FROM merit_badges ORDER BY isEagle DESC, name ASC")
    fun observeMeritBadges(): Flow<List<MeritBadgeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeritBadges(badges: List<MeritBadgeEntity>)

    // Scout Progress
    @Query("SELECT * FROM scout_badge_progress ORDER BY updatedAt DESC")
    fun observeScoutProgress(): Flow<List<ScoutProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScoutProgress(progress: ScoutProgressEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertScoutProgressList(list: List<ScoutProgressEntity>)

    @Query("DELETE FROM scout_badge_progress WHERE id = :id")
    suspend fun deleteScoutProgress(id: String)

    // Merit Badge Sessions
    @Query("SELECT * FROM mb_sessions ORDER BY dateIso ASC, startTime ASC")
    fun observeMbSessions(): Flow<List<MbSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMbSession(session: MbSessionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMbSessions(sessions: List<MbSessionEntity>)

    @Query("DELETE FROM mb_sessions WHERE id = :id")
    suspend fun deleteMbSession(id: String)

    // Council Events
    @Query("SELECT * FROM council_events ORDER BY dateIso ASC")
    fun observeCouncilEvents(): Flow<List<CouncilEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCouncilEvent(event: CouncilEventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCouncilEvents(events: List<CouncilEventEntity>)

    @Query("DELETE FROM council_events WHERE id = :id")
    suspend fun deleteCouncilEvent(id: String)

    // Clinics
    @Query("SELECT * FROM clinics ORDER BY oneWayMiles ASC")
    fun observeClinics(): Flow<List<ClinicEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClinics(clinics: List<ClinicEntity>)

    // Shifts
    @Query("SELECT * FROM shifts ORDER BY dateIso DESC, startTime ASC")
    fun observeShifts(): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts WHERE id = :id LIMIT 1")
    suspend fun getShiftById(id: String): ShiftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShift(shift: ShiftEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertShifts(shifts: List<ShiftEntity>)

    @Query("DELETE FROM shifts WHERE id = :id")
    suspend fun deleteShift(id: String)

    // Vehicles & Service Logs
    @Query("SELECT * FROM vehicles ORDER BY year DESC")
    fun observeVehicles(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE id = :id LIMIT 1")
    suspend fun getVehicleById(id: String): VehicleEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVehicles(vehicles: List<VehicleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicle(vehicle: VehicleEntity)

    @Update
    suspend fun updateVehicle(vehicle: VehicleEntity)

    @Query("SELECT * FROM vehicle_service_logs ORDER BY dateIso DESC")
    fun observeServiceLogs(): Flow<List<ServiceLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceLog(log: ServiceLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertServiceLogs(logs: List<ServiceLogEntity>)

    // Family Hub
    @Query("SELECT * FROM family_items ORDER BY completed ASC, dueDateIso ASC, createdAt DESC")
    fun observeFamilyItems(): Flow<List<FamilyItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFamilyItem(item: FamilyItemEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFamilyItems(items: List<FamilyItemEntity>)

    @Query("DELETE FROM family_items WHERE id = :id")
    suspend fun deleteFamilyItem(id: String)

    // Anchor Journal
    @Query("SELECT * FROM journal_entries ORDER BY entryDateIso DESC, mode ASC")
    fun observeJournalEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE entryDateIso = :dateIso AND mode = :mode LIMIT 1")
    suspend fun getJournalEntry(dateIso: String, mode: String): JournalEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJournalEntry(entry: JournalEntryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertJournalEntries(entries: List<JournalEntryEntity>)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteJournalEntry(id: String)

    // Downtime Locker
    @Query("SELECT * FROM downtime_games ORDER BY id ASC")
    fun observeDowntimeGames(): Flow<List<DowntimeGameEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDowntimeGame(game: DowntimeGameEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDowntimeGames(games: List<DowntimeGameEntity>)

    @Query("SELECT * FROM philly_teams ORDER BY id ASC")
    fun observePhillyTeams(): Flow<List<PhillyTeamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPhillyTeam(team: PhillyTeamEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPhillyTeams(teams: List<PhillyTeamEntity>)

    // Multi-Account Google Connections
    @Query("SELECT * FROM google_accounts ORDER BY addedAt ASC")
    fun observeGoogleAccounts(): Flow<List<GoogleAccountEntity>>

    @Query("SELECT * FROM google_accounts ORDER BY addedAt ASC")
    suspend fun getAllGoogleAccounts(): List<GoogleAccountEntity>

    @Query("SELECT * FROM google_accounts WHERE email = :email LIMIT 1")
    suspend fun getGoogleAccount(email: String): GoogleAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoogleAccount(account: GoogleAccountEntity)

    @Query("DELETE FROM google_accounts WHERE email = :email")
    suspend fun deleteGoogleAccount(email: String)

    // Dedicated Time Clock & Hours Tracker
    @Query("SELECT * FROM time_entries ORDER BY dateIso DESC, clockInEpochMs DESC, clockInTime DESC")
    fun observeTimeEntries(): Flow<List<TimeEntryEntity>>

    @Query("SELECT * FROM time_entries WHERE clockOutEpochMs = 0 AND clockOutTime = '' ORDER BY clockInEpochMs DESC LIMIT 1")
    suspend fun getActiveTimeEntry(): TimeEntryEntity?

    @Query("SELECT * FROM time_entries WHERE id = :id LIMIT 1")
    suspend fun getTimeEntryById(id: String): TimeEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimeEntry(entry: TimeEntryEntity)

    @Query("DELETE FROM time_entries WHERE id = :id")
    suspend fun deleteTimeEntry(id: String)

    // Clinic Site Playbooks (Per-Office Field Guide)
    @Query("SELECT * FROM clinic_playbooks")
    fun observeClinicPlaybooks(): Flow<List<ClinicPlaybookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClinicPlaybook(playbook: ClinicPlaybookEntity)

    // Credentials, YPT & CEU Renewal Vault
    @Query("SELECT * FROM credentials_vault ORDER BY category ASC, title ASC")
    fun observeCredentials(): Flow<List<CredentialEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCredentialsIgnore(items: List<CredentialEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCredential(item: CredentialEntity)

    @Query("DELETE FROM credentials_vault WHERE id = :id")
    suspend fun deleteCredential(id: String)

    // Frontier District Unit Commissioner Touchpoint Log
    @Query("SELECT * FROM commissioner_logs ORDER BY contactDateIso DESC, id DESC")
    fun observeCommissionerLogs(): Flow<List<CommissionerLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommissionerLog(log: CommissionerLogEntity)

    @Query("DELETE FROM commissioner_logs WHERE id = :id")
    suspend fun deleteCommissionerLog(id: String)
}


