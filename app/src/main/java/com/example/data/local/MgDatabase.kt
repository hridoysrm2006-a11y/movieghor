package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedContentEntity::class,
        WatchHistoryEntity::class,
        MyListEntity::class,
        RecentSearchEntity::class,
        LocalNotificationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MgDatabase : RoomDatabase() {
    abstract fun mgDao(): MgDao

    companion object {
        @Volatile
        private var INSTANCE: MgDatabase? = null

        fun getInstance(context: Context): MgDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MgDatabase::class.java,
                    "mg_streaming.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
