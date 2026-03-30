package com.example.spanishconjugation.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LevelProgressDao {

    @Query("SELECT * FROM level_progress ORDER BY level ASC")
    fun getAll(): Flow<List<LevelProgress>>

    @Query("SELECT * FROM level_progress WHERE level = :level")
    suspend fun getByLevel(level: Int): LevelProgress?

    @Query("SELECT level FROM level_progress WHERE unlocked = 1 AND level > 0 ORDER BY level ASC")
    suspend fun getUnlockedLevelNumbers(): List<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: LevelProgress)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(progress: LevelProgress)
}
