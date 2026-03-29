package com.example.spanishconjugation.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "level_progress")
data class LevelProgress(
    @PrimaryKey val level: Int,
    val unlocked: Boolean,
    val completed: Boolean,
    val bestScore: Int
)
