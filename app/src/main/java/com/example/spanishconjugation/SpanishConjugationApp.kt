package com.example.spanishconjugation

import android.app.Application
import com.example.spanishconjugation.data.DailyQuestRepository
import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.data.SettingsRepository
import com.example.spanishconjugation.data.local.AppDatabase
import com.example.spanishconjugation.data.local.DailyQuestDao
import com.example.spanishconjugation.data.local.LevelProgressDao
import com.example.spanishconjugation.util.AppClock
import com.example.spanishconjugation.util.SystemClock

class SpanishConjugationApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val dao: LevelProgressDao by lazy { database.levelProgressDao() }
    val dailyQuestDao: DailyQuestDao by lazy { database.dailyQuestDao() }
    val questionRepository: QuestionRepository by lazy { QuestionRepository(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val appClock: AppClock by lazy { SystemClock() }
    val dailyQuestRepository: DailyQuestRepository by lazy {
        DailyQuestRepository(dailyQuestDao, dao, questionRepository, settingsRepository, appClock)
    }
}
