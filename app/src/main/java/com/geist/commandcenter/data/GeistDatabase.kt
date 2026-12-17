package com.geist.commandcenter.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
    ],
    version = 1,
    exportSchema = false
)
abstract class GeistDatabase : RoomDatabase() {
    abstract fun dao(): GeistDao

    companion object {
        @Volatile
        private var INSTANCE: GeistDatabase? = null

        fun getInstance(context: Context): GeistDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GeistDatabase::class.java,
                    "geist_command_center.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
