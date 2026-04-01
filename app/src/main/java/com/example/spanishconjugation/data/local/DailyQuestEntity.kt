package com.example.spanishconjugation.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_quest")
data class DailyQuestEntity(
    @PrimaryKey val date: String,
    val type: DailyQuestType,
    val targetCount: Int,
    val targetLevelId: Int?,
    val progressCount: Int,
    val status: QuestStatus,
    val isRecoveryQuest: Boolean
)

enum class DailyQuestType {
    COMPLETE_N_LEVELS,
    COMPLETE_SPECIFIC_LEVEL,
    COMPLETE_RANDOM_RUN
}

enum class QuestStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED,
    MISSED
}
