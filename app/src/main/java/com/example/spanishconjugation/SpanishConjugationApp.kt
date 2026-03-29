package com.example.spanishconjugation

import android.app.Application
import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.data.local.AppDatabase
import com.example.spanishconjugation.data.local.LevelProgressDao

class SpanishConjugationApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val dao: LevelProgressDao by lazy { database.levelProgressDao() }
    val questionRepository: QuestionRepository by lazy { QuestionRepository(this) }
}
