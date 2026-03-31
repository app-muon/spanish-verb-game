package com.example.spanishconjugation.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "streak_state")
data class StreakStateEntity(
    @PrimaryKey val id: Int = 0,
    val currentStreak: Int,
    val lastCompletedDate: String?,
    val recoveryPendingFromDate: String?,
    val streakLostOnDate: String? = null
)
