package com.upright.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PostureEventEntity::class,
        PausePatternEntity::class,
        DailySummaryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class UpRightDatabase : RoomDatabase() {

    abstract fun postureEventDao(): PostureEventDao
    abstract fun pausePatternDao(): PausePatternDao
    abstract fun dailySummaryDao(): DailySummaryDao

    companion object {
        private const val DATABASE_NAME = "upright_database"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS daily_summaries (
                        dayKey INTEGER NOT NULL PRIMARY KEY,
                        goodSamples INTEGER NOT NULL DEFAULT 0,
                        concerningSamples INTEGER NOT NULL DEFAULT 0,
                        ignoredSamples INTEGER NOT NULL DEFAULT 0,
                        monitoringSeconds INTEGER NOT NULL DEFAULT 0,
                        pitchSumDegrees REAL NOT NULL DEFAULT 0.0,
                        pitchSampleCount INTEGER NOT NULL DEFAULT 0,
                        stepsObserved INTEGER NOT NULL DEFAULT 0,
                        peakSedentaryMinutes INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: UpRightDatabase? = null

        fun getInstance(context: Context): UpRightDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UpRightDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
