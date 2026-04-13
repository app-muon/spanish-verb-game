package com.example.spanishconjugation.data

import android.content.Context
import com.example.spanishconjugation.config.GameConfig
import com.example.spanishconjugation.data.model.Level
import com.example.spanishconjugation.data.model.Question
import com.example.spanishconjugation.data.model.QuestionsData
import com.google.gson.Gson
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

open class QuestionRepository {

    private val context: Context?

    constructor(context: Context) {
        this.context = context
    }

    protected constructor() {
        this.context = null
    }

    companion object {
        const val RANDOM_STANDARD_LEVEL = -1
        const val RANDOM_LEVEL = 0
    }

    @Volatile
    private var cachedData: QuestionsData? = null

    @Volatile
    private var questionMap: Map<String, Question> = emptyMap()

    @Synchronized
    private fun ensureLoaded() {
        if (cachedData != null) return
        val stream = requireNotNull(context) {
            "QuestionRepository requires a Context when loading bundled questions."
        }.assets.open("questions.json")
        val reader = InputStreamReader(stream, Charsets.UTF_8)
        val rawData = reader.use { Gson().fromJson(it, QuestionsData::class.java) }
        val data = QuestionsData(
            levels = rawData.levels.map { level ->
                level.copy(
                    questions = level.questions.map { question ->
                        question.copy(level = level.level)
                    }
                )
            }
        )
        cachedData = data
        questionMap = data.levels
            .flatMap { it.questions }
            .associateBy { it.id }
    }

    open suspend fun preload() {
        withContext(Dispatchers.IO) {
            ensureLoaded()
        }
    }

    open fun getLevels(): List<Level> {
        ensureLoaded()
        return cachedData!!.levels.filter { it.questions.isNotEmpty() }
    }

    open fun getLevel(levelNum: Int): Level {
        if (levelNum == RANDOM_STANDARD_LEVEL) {
            return Level(
                level = RANDOM_STANDARD_LEVEL,
                name = "Random level",
                tense = "Unlocked Levels",
                grammarNote = "One unlocked standard level selected at random, then played as a normal level.",
                questions = emptyList()
            )
        }
        if (levelNum == RANDOM_LEVEL) {
            return Level(
                level = RANDOM_LEVEL,
                name = "Random",
                tense = "Mixed Practice",
                grammarNote = "Thirty questions selected at random from the levels you have already unlocked.",
                questions = emptyList()
            )
        }
        ensureLoaded()
        return cachedData!!.levels.first { it.level == levelNum }
    }

    open fun getLevelOrNull(levelNum: Int): Level? {
        if (levelNum == RANDOM_STANDARD_LEVEL || levelNum == RANDOM_LEVEL) {
            return getLevel(levelNum)
        }
        return runCatching { getLevel(levelNum) }.getOrNull()
    }

    open fun getQuestionsForAttempt(levelNum: Int, unlockedLevels: List<Int> = emptyList()): List<Question> {
        ensureLoaded()
        if (levelNum == RANDOM_LEVEL) {
            val pool = cachedData!!.levels
                .filter { it.level in unlockedLevels }
                .flatMap { it.questions }
            return pool.shuffled().take(GameConfig.QUESTIONS_PER_ATTEMPT)
        }
        val level = getLevel(levelNum)
        return level.questions.shuffled().take(GameConfig.QUESTIONS_PER_ATTEMPT)
    }

    open fun chooseRandomUnlockedLevel(unlockedLevels: List<Int>): Int? {
        if (unlockedLevels.isEmpty()) return null
        return unlockedLevels.random(Random)
    }

    open fun getQuestionsByIds(ids: List<String>): List<Question> {
        ensureLoaded()
        return ids.mapNotNull { questionMap[it] }
    }
}
