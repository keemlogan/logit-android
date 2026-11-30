package com.logit.app.log.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `history_point` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `lat` REAL NOT NULL, `lng` REAL NOT NULL, `time` INTEGER NOT NULL)"
                )
            }
        }

        fun getInstance(context: Context): LogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LogDatabase::class.java,
                    "logit_database"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
