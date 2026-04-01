package com.example.spanishconjugation.data.local

import androidx.room.TypeConverter

class RoomConverters {

    @TypeConverter
    fun fromDailyQuestType(value: DailyQuestType): String = value.name

    @TypeConverter
    fun toDailyQuestType(value: String): DailyQuestType = DailyQuestType.valueOf(value)

    @TypeConverter
    fun fromQuestStatus(value: QuestStatus): String = value.name

    @TypeConverter
    fun toQuestStatus(value: String): QuestStatus = QuestStatus.valueOf(value)
}
