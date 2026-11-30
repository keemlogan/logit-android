package com.logit.app.log.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RunningLogEntity::class,
        RunningPointEntity::class,
        RunningSpotEntity::class,
        HistoryPointEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LogDatabase : RoomDatabase() {

    abstract fun runningLogDao(): RunningLogDao
    abstract fun historyPointDao(): HistoryPointDao

    companion object {
        @Volatile
        private var INSTANCE: LogDatabase? = null

        fun getInstance(context: Context): LogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LogDatabase::class.java,
                    "logit_database"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
