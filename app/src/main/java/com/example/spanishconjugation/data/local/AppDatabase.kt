package com.example.spanishconjugation.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.spanishconjugation.config.GameConfig
import com.example.spanishconjugation.data.QuestionRepository

@Database(
    entities = [LevelProgress::class, DailyQuestEntity::class, StreakStateEntity::class],
    version = 3,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun levelProgressDao(): LevelProgressDao
    abstract fun dailyQuestDao(): DailyQuestDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "spanish_conjugation.db"
            )
                .addCallback(PrepopulateCallback())
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS daily_quest (
                        date TEXT NOT NULL PRIMARY KEY,
                        type TEXT NOT NULL,
                        targetCount INTEGER NOT NULL,
                        targetLevelId INTEGER,
                        progressCount INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        isRecoveryQuest INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS streak_state (
                        id INTEGER NOT NULL PRIMARY KEY,
                        currentStreak INTEGER NOT NULL,
                        lastCompletedDate TEXT,
                        recoveryPendingFromDate TEXT,
                        streakLostOnDate TEXT
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE level_progress ADD COLUMN successfulCompletions INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE level_progress ADD COLUMN attemptCount INTEGER NOT NULL DEFAULT 0"
                )
            }
        }
    }

    private class PrepopulateCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            seedLevels(db)
        }

        override fun onOpen(db: SupportSQLiteDatabase) {
            super.onOpen(db)
            seedLevels(db)
        }

        private fun seedLevels(db: SupportSQLiteDatabase) {
            for (level in QuestionRepository.RANDOM_LEVEL..GameConfig.MAX_STANDARD_LEVEL) {
                val unlocked = if (level <= 1) 1 else 0
                db.execSQL(
                    "INSERT OR IGNORE INTO level_progress (level, unlocked, completed, bestScore, successfulCompletions, attemptCount) VALUES (?, ?, 0, 0, 0, 0)",
                    arrayOf(level, unlocked)
                )
            }
        }
    }
}
