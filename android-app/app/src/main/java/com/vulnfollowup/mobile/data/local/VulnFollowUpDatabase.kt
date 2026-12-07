package com.vulnfollowup.mobile.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VulnerabilityEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VulnFollowUpDatabase : RoomDatabase() {

    abstract fun vulnerabilityDao(): VulnerabilityDao

    companion object {
        @Volatile
        private var INSTANCE: VulnFollowUpDatabase? = null

        fun getInstance(context: Context): VulnFollowUpDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VulnFollowUpDatabase::class.java,
                    "vulnfollowup_offline_cache.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
