package com.example.spanishconjugation.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.spanishconjugation.config.GameConfig
import com.example.spanishconjugation.data.QuestionRepository

@Database(entities = [LevelProgress::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {

    abstract fun levelProgressDao(): LevelProgressDao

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
                .build()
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
                    "INSERT OR IGNORE INTO level_progress (level, unlocked, completed, bestScore) VALUES (?, ?, 0, 0)",
                    arrayOf(level, unlocked)
                )
            }
        }
    }
}
