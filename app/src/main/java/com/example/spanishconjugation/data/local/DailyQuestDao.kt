package com.example.spanishconjugation.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyQuestDao {

    @Query("SELECT * FROM daily_quest WHERE date = :date")
    suspend fun getQuestForDate(date: String): DailyQuestEntity?

    @Query("SELECT * FROM daily_quest ORDER BY date DESC LIMIT 1")
    suspend fun getMostRecentQuest(): DailyQuestEntity?

    @Query("SELECT * FROM daily_quest WHERE date < :date ORDER BY date DESC LIMIT 1")
    suspend fun getMostRecentQuestBefore(date: String): DailyQuestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(quest: DailyQuestEntity)

    @Query("SELECT * FROM daily_quest WHERE date = :date")
    fun observeQuestForDate(date: String): Flow<DailyQuestEntity?>

    @Query("SELECT * FROM streak_state WHERE id = 0")
    suspend fun getStreakState(): StreakStateEntity?

    @Query("SELECT * FROM streak_state WHERE id = 0")
    fun observeStreakState(): Flow<StreakStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreakState(state: StreakStateEntity)
}
