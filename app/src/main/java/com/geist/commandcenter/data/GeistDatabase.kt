package com.geist.commandcenter.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SettingEntity::class,
        MeritBadgeEntity::class,
        ScoutProgressEntity::class,
        MbSessionEntity::class,
        CouncilEventEntity::class,
        ClinicEntity::class,
        ShiftEntity::class,
        VehicleEntity::class,
        ServiceLogEntity::class,
        FamilyItemEntity::class,
        JournalEntryEntity::class,
        DowntimeGameEntity::class,
        PhillyTeamEntity::class,
        GoogleAccountEntity::class,
        TimeEntryEntity::class,
        ClinicPlaybookEntity::class,
        CredentialEntity::class,
        CommissionerLogEntity::class,
    ],
    version = 5,
    exportSchema = false
)
abstract class GeistDatabase : RoomDatabase() {
    abstract fun dao(): GeistDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS google_accounts (
                        email TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        roleLabel TEXT NOT NULL,
                        source TEXT NOT NULL,
                        accessToken TEXT NOT NULL,
                        refreshToken TEXT NOT NULL,
                        tokenExpiresAt INTEGER NOT NULL,
                        syncCalendar INTEGER NOT NULL,
                        syncDrive INTEGER NOT NULL,
                        syncTasks INTEGER NOT NULL,
                        syncGmail INTEGER NOT NULL,
                        addedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clinics ADD COLUMN address TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE clinics ADD COLUMN state TEXT NOT NULL DEFAULT 'PA'")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS time_entries (
                        id TEXT NOT NULL PRIMARY KEY,
                        dateIso TEXT NOT NULL,
                        clinicId TEXT NOT NULL,
                        clockInTime TEXT NOT NULL,
                        clockOutTime TEXT NOT NULL,
                        clockInEpochMs INTEGER NOT NULL,
                        clockOutEpochMs INTEGER NOT NULL,
                        breakMinutes INTEGER NOT NULL,
                        breakStartEpochMs INTEGER NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS clinic_playbooks (
                        clinicId TEXT NOT NULL PRIMARY KEY,
                        doorCodes TEXT NOT NULL,
                        parkingNote TEXT NOT NULL,
                        providerPrefs TEXT NOT NULL,
                        wifiInfo TEXT NOT NULL,
                        lunchSpot TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS credentials_vault (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        credentialNumber TEXT NOT NULL,
                        expirationDateIso TEXT NOT NULL,
                        ceuEarned REAL NOT NULL,
                        ceuTarget REAL NOT NULL,
                        referenceUrl TEXT NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS commissioner_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        unitName TEXT NOT NULL,
                        contactDateIso TEXT NOT NULL,
                        touchpointType TEXT NOT NULL,
                        healthStatus TEXT NOT NULL,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: GeistDatabase? = null

        fun getInstance(context: Context): GeistDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GeistDatabase::class.java,
                    "geist_command_center.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
