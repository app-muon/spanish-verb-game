package com.example.spanishconjugation.data

import android.content.Context
import com.example.spanishconjugation.data.model.Level
import com.example.spanishconjugation.data.model.Question
import com.example.spanishconjugation.data.model.QuestionsData
import com.google.gson.Gson
import java.io.InputStreamReader

open class QuestionRepository(private val context: Context?) {

    private var cachedData: QuestionsData? = null
    private var questionMap: Map<String, Question> = emptyMap()

    private fun ensureLoaded() {
        if (cachedData != null) return
        val stream = context!!.assets.open("questions.json")
        val reader = InputStreamReader(stream, Charsets.UTF_8)
        val data = reader.use { Gson().fromJson(it, QuestionsData::class.java) }
        cachedData = data
        questionMap = data.levels
            .flatMap { it.questions }
            .associateBy { it.id }
    }

    open fun getLevels(): List<Level> {
        ensureLoaded()
        return cachedData!!.levels.filter { it.questions.isNotEmpty() }
    }

    open fun getLevel(levelNum: Int): Level {
        ensureLoaded()
        return cachedData!!.levels.first { it.level == levelNum }
    }

    open fun getQuestionsForAttempt(levelNum: Int): List<Question> {
        ensureLoaded()
        val level = getLevel(levelNum)
        return level.questions.shuffled().take(30)
    }

    open fun getQuestionsByIds(ids: List<String>): List<Question> {
        ensureLoaded()
        return ids.mapNotNull { questionMap[it] }
    }
}
