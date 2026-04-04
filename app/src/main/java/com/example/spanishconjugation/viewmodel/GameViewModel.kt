package com.example.spanishconjugation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spanishconjugation.config.GameConfig
import com.example.spanishconjugation.data.DailyQuestRepository
import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.data.local.LevelProgressDao
import com.example.spanishconjugation.data.model.Question
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class FeedbackState {
    NONE, CORRECT_FIRST, WRONG_FIRST, CORRECT_SECOND, WRONG_SECOND
}

data class IncorrectRecord(
    val questionId: String,
    val template: String,
    val infinitive: String,
    val userAnswers: List<String>,
    val correctAnswer: String
)

sealed class GameUiState {
    data object Loading : GameUiState()

    data class LevelIntro(
        val levelNum: Int,
        val name: String,
        val tense: String,
        val grammarNote: String
    ) : GameUiState()

    data class Questioning(
        val questionIndex: Int,
        val totalQuestions: Int,
        val tense: String,
        val template: String,
        val infinitive: String,
        val subjectPrompt: String,
        val userInput: String,
        val attemptNumber: Int,
        val feedback: FeedbackState,
        val score: Int
    ) : GameUiState()

    data class ShowingResult(
        val questionIndex: Int,
        val totalQuestions: Int,
        val tense: String,
        val template: String,
        val infinitive: String,
        val subjectPrompt: String,
        val sentenceEs: String,
        val sentenceEn: String,
        val answer: String,
        val incorrectAttempts: List<String>,
        val score: Int
    ) : GameUiState()

    data class LevelEnd(
        val levelNum: Int,
        val score: Int,
        val totalQuestions: Int,
        val passed: Boolean,
        val incorrectAnswers: List<IncorrectRecord>
    ) : GameUiState()
}

class GameViewModel(
    private val dao: LevelProgressDao,
    private val repository: QuestionRepository,
    private val savedStateHandle: SavedStateHandle,
    private val dailyQuestRepository: DailyQuestRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow<GameUiState>(GameUiState.Loading)
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var questions: List<Question> = emptyList()
    private var currentIndex: Int = 0
    private var score: Int = 0
    private var attemptNumber: Int = 1
    private var currentLevelNum: Int = 0
    private var currentLevelTense: String = ""
    private var incorrectAnswers: MutableList<IncorrectRecord> = mutableListOf()
    private var autoAdvanceJob: Job? = null
    private var levelEndJob: Job? = null

    companion object {
        private const val KEY_REQUESTED_LEVEL_NUM = "savedRequestedLevelNum"
        private const val KEY_LEVEL_NUM = "savedLevelNum"
        private const val KEY_QUESTION_IDS = "savedQuestionIds"
        private const val KEY_PHASE = "savedPhase"
        private const val KEY_QUESTION_INDEX = "savedQuestionIndex"
        private const val KEY_SCORE = "savedScore"
        private const val KEY_ATTEMPT_NUMBER = "savedAttemptNumber"
        private const val KEY_INPUT_TEXT = "savedInputText"
        private const val KEY_INCORRECT_JSON = "savedIncorrectAnswersJson"
        private const val KEY_CURRENT_INCORRECT_ATTEMPTS_JSON = "savedCurrentIncorrectAttemptsJson"
        private const val KEY_DAILY_QUEST_RUN_CREDITED = "savedDailyQuestRunCredited"
    }

    fun startLevel(levelNum: Int) {
        if (levelNum == QuestionRepository.RANDOM_STANDARD_LEVEL) {
            startRandomUnlockedLevel()
            return
        }

        startResolvedLevel(requestedLevelNum = levelNum, actualLevelNum = levelNum)
    }

    private fun startRandomUnlockedLevel() {
        val savedRequestedLevel = savedStateHandle.get<Int>(KEY_REQUESTED_LEVEL_NUM)
        val savedLevel = savedStateHandle.get<Int>(KEY_LEVEL_NUM)

        if (
            savedRequestedLevel == QuestionRepository.RANDOM_STANDARD_LEVEL &&
            savedLevel != null &&
            savedLevel > QuestionRepository.RANDOM_LEVEL
        ) {
            restoreState(savedLevel)
            return
        }

        clearGameState()
        _uiState.value = GameUiState.Loading

        viewModelScope.launch {
            val unlockedLevels = dao.getUnlockedLevelNumbers()
            val selectedLevel = repository.chooseRandomUnlockedLevel(unlockedLevels)
            if (selectedLevel == null) {
                _uiState.value = GameUiState.LevelIntro(
                    levelNum = QuestionRepository.RANDOM_STANDARD_LEVEL,
                    name = "Random level",
                    tense = "Unlocked Levels",
                    grammarNote = "Unlock a standard level first to use this mode."
                )
                return@launch
            }
            startResolvedLevel(
                requestedLevelNum = QuestionRepository.RANDOM_STANDARD_LEVEL,
                actualLevelNum = selectedLevel
            )
        }
    }

    private fun startResolvedLevel(requestedLevelNum: Int, actualLevelNum: Int) {
        val savedRequestedLevel = savedStateHandle.get<Int>(KEY_REQUESTED_LEVEL_NUM)
        val savedLevel = savedStateHandle.get<Int>(KEY_LEVEL_NUM)

        if (savedRequestedLevel == requestedLevelNum && savedLevel == actualLevelNum) {
            restoreState(actualLevelNum)
        } else {
            clearGameState()
            initFreshLevel(requestedLevelNum, actualLevelNum)
        }
    }

    private fun initFreshLevel(requestedLevelNum: Int, actualLevelNum: Int) {
        currentLevelNum = actualLevelNum
        _uiState.value = GameUiState.Loading

        viewModelScope.launch {
            repository.preload()
            val level = repository.getLevel(actualLevelNum)
            currentLevelTense = level.tense
            val unlockedLevels = if (actualLevelNum == QuestionRepository.RANDOM_LEVEL) {
                dao.getUnlockedLevelNumbers()
            } else {
                emptyList()
            }
            questions = repository.getQuestionsForAttempt(actualLevelNum, unlockedLevels)
            currentIndex = 0
            score = 0
            attemptNumber = 1
            incorrectAnswers = mutableListOf()

            savedStateHandle[KEY_REQUESTED_LEVEL_NUM] = requestedLevelNum
            savedStateHandle[KEY_LEVEL_NUM] = actualLevelNum
            savedStateHandle[KEY_QUESTION_IDS] = ArrayList(questions.map { it.id })
            savedStateHandle[KEY_PHASE] = "intro"
            savedStateHandle[KEY_QUESTION_INDEX] = 0
            savedStateHandle[KEY_SCORE] = 0
            savedStateHandle[KEY_ATTEMPT_NUMBER] = 1
            savedStateHandle[KEY_INPUT_TEXT] = ""
            savedStateHandle[KEY_INCORRECT_JSON] = "[]"
            savedStateHandle[KEY_CURRENT_INCORRECT_ATTEMPTS_JSON] = "[]"
            savedStateHandle[KEY_DAILY_QUEST_RUN_CREDITED] = false

            _uiState.value = GameUiState.LevelIntro(
                levelNum = actualLevelNum,
                name = level.name,
                tense = level.tense,
                grammarNote = level.grammarNote
            )
        }
    }

    private fun restoreState(levelNum: Int) {
        currentLevelNum = levelNum
        val requestedLevelNum = savedStateHandle.get<Int>(KEY_REQUESTED_LEVEL_NUM) ?: levelNum
        val questionIds = savedStateHandle.get<ArrayList<String>>(KEY_QUESTION_IDS)
            ?: return initFreshLevel(requestedLevelNum, levelNum)
        currentIndex = savedStateHandle.get<Int>(KEY_QUESTION_INDEX) ?: 0
        score = savedStateHandle.get<Int>(KEY_SCORE) ?: 0
        attemptNumber = savedStateHandle.get<Int>(KEY_ATTEMPT_NUMBER) ?: 1
        incorrectAnswers = deserializeIncorrect(savedStateHandle.get<String>(KEY_INCORRECT_JSON))

        val phase = savedStateHandle.get<String>(KEY_PHASE) ?: "intro"
        val savedInput = savedStateHandle.get<String>(KEY_INPUT_TEXT) ?: ""
        _uiState.value = GameUiState.Loading

        viewModelScope.launch {
            repository.preload()
            currentLevelTense = repository.getLevel(levelNum).tense
            questions = repository.getQuestionsByIds(questionIds)
            if (questions.size != questionIds.size) {
                initFreshLevel(requestedLevelNum, levelNum)
                return@launch
            }

            when (phase) {
                "intro" -> {
                    val level = repository.getLevel(levelNum)
                    _uiState.value = GameUiState.LevelIntro(
                        levelNum = levelNum,
                        name = level.name,
                        tense = level.tense,
                        grammarNote = level.grammarNote
                    )
                }
                "questioning" -> {
                    if (currentIndex < questions.size) {
                        val q = questions[currentIndex]
                        _uiState.value = GameUiState.Questioning(
                            questionIndex = currentIndex + 1,
                            totalQuestions = questions.size,
                            tense = tenseFor(q),
                            template = q.template,
                            infinitive = q.infinitive,
                            subjectPrompt = subjectPromptFor(q),
                            userInput = savedInput,
                            attemptNumber = attemptNumber,
                            feedback = FeedbackState.NONE,
                            score = score
                        )
                    } else {
                        showLevelEnd()
                    }
                }
                "result" -> {
                    if (currentIndex < questions.size) {
                        val q = questions[currentIndex]
                        _uiState.value = GameUiState.ShowingResult(
                            questionIndex = currentIndex + 1,
                            totalQuestions = questions.size,
                            tense = tenseFor(q),
                            template = q.template,
                            infinitive = q.infinitive,
                            subjectPrompt = subjectPromptFor(q),
                            sentenceEs = q.sentenceEs,
                            sentenceEn = q.sentenceEn,
                            answer = q.answer,
                            incorrectAttempts = deserializeStringList(
                                savedStateHandle.get<String>(KEY_CURRENT_INCORRECT_ATTEMPTS_JSON)
                            ),
                            score = score
                        )
                    } else {
                        showLevelEnd()
                    }
                }
                "end" -> showLevelEnd(
                    awardDailyQuestCredit = savedStateHandle.get<Boolean>(KEY_DAILY_QUEST_RUN_CREDITED) != true
                )
                else -> initFreshLevel(requestedLevelNum, levelNum)
            }
        }
    }

    fun beginQuestions() {
        if (questions.isEmpty()) return
        currentIndex = 0
        attemptNumber = 1
        savedStateHandle[KEY_PHASE] = "questioning"
        savedStateHandle[KEY_QUESTION_INDEX] = 0
        savedStateHandle[KEY_ATTEMPT_NUMBER] = 1
        savedStateHandle[KEY_INPUT_TEXT] = ""
        savedStateHandle[KEY_CURRENT_INCORRECT_ATTEMPTS_JSON] = "[]"
        savedStateHandle[KEY_DAILY_QUEST_RUN_CREDITED] = false
        showCurrentQuestion("")
    }

    fun updateInput(text: String) {
        savedStateHandle[KEY_INPUT_TEXT] = text
        val current = _uiState.value
        if (current is GameUiState.Questioning) {
            _uiState.value = current.copy(userInput = text)
        }
    }

    fun submitAnswer(userInput: String) {
        val currentState = _uiState.value as? GameUiState.Questioning ?: return
        if (currentState.feedback != FeedbackState.NONE) return
        if (currentIndex >= questions.size) return
        val question = questions[currentIndex]
        val isCorrect = userInput.trim().equals(question.answer, ignoreCase = true)

        autoAdvanceJob?.cancel()

        if (attemptNumber == 1) {
            if (isCorrect) {
                score++
                savedStateHandle[KEY_SCORE] = score
                savedStateHandle[KEY_CURRENT_INCORRECT_ATTEMPTS_JSON] = "[]"
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.CORRECT_FIRST,
                    score = score
                ) ?: return
                showResult()
            } else {
                savedStateHandle[KEY_CURRENT_INCORRECT_ATTEMPTS_JSON] = serializeStringList(
                    listOf(userInput.trim())
                )
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.WRONG_FIRST,
                    userInput = userInput.trim()
                ) ?: return

                autoAdvanceJob = viewModelScope.launch {
                    delay(GameConfig.FIRST_WRONG_DELAY_MS)
                    attemptNumber = 2
                    savedStateHandle[KEY_ATTEMPT_NUMBER] = 2
                    savedStateHandle[KEY_INPUT_TEXT] = ""
                    _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                        userInput = "",
                        attemptNumber = 2,
                        feedback = FeedbackState.NONE
                    ) ?: return@launch
                }
            }
        } else {
            if (isCorrect) {
                score++
                savedStateHandle[KEY_SCORE] = score
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.CORRECT_SECOND,
                    score = score
                ) ?: return
                showResult()
            } else {
                val currentIncorrectAttempts = deserializeStringList(
                    savedStateHandle.get<String>(KEY_CURRENT_INCORRECT_ATTEMPTS_JSON)
                ) + userInput.trim()
                savedStateHandle[KEY_CURRENT_INCORRECT_ATTEMPTS_JSON] =
                    serializeStringList(currentIncorrectAttempts)
                incorrectAnswers.add(
                    IncorrectRecord(
                        questionId = question.id,
                        template = question.template,
                        infinitive = question.infinitive,
                        userAnswers = currentIncorrectAttempts,
                        correctAnswer = question.answer
                    )
                )
                savedStateHandle[KEY_INCORRECT_JSON] = serializeIncorrect(incorrectAnswers)
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.WRONG_SECOND
                ) ?: return
            }

            if (!isCorrect) {
                viewModelScope.launch {
                    delay(GameConfig.FINAL_WRONG_DELAY_MS)
                    showResult()
                }
            }
        }
    }

    private fun showResult() {
        if (currentIndex >= questions.size) return
        val q = questions[currentIndex]
        savedStateHandle[KEY_PHASE] = "result"
        _uiState.value = GameUiState.ShowingResult(
            questionIndex = currentIndex + 1,
            totalQuestions = questions.size,
            tense = tenseFor(q),
            template = q.template,
            infinitive = q.infinitive,
            subjectPrompt = subjectPromptFor(q),
            sentenceEs = q.sentenceEs,
            sentenceEn = q.sentenceEn,
            answer = q.answer,
            incorrectAttempts = deserializeStringList(
                savedStateHandle.get<String>(KEY_CURRENT_INCORRECT_ATTEMPTS_JSON)
            ),
            score = score
        )
    }

    fun advanceFromResult() {
        autoAdvanceJob?.cancel()
        advanceToNextQuestion()
    }

    private fun advanceToNextQuestion() {
        currentIndex++
        attemptNumber = 1
        savedStateHandle[KEY_QUESTION_INDEX] = currentIndex
        savedStateHandle[KEY_ATTEMPT_NUMBER] = 1
        savedStateHandle[KEY_INPUT_TEXT] = ""
        savedStateHandle[KEY_CURRENT_INCORRECT_ATTEMPTS_JSON] = "[]"

        if (currentIndex >= questions.size) {
            showLevelEnd()
        } else {
            savedStateHandle[KEY_PHASE] = "questioning"
            showCurrentQuestion("")
        }
    }

    private fun showCurrentQuestion(input: String) {
        val q = questions[currentIndex]
        _uiState.value = GameUiState.Questioning(
            questionIndex = currentIndex + 1,
            totalQuestions = questions.size,
            tense = tenseFor(q),
            template = q.template,
            infinitive = q.infinitive,
            subjectPrompt = subjectPromptFor(q),
            userInput = input,
            attemptNumber = attemptNumber,
            feedback = FeedbackState.NONE,
            score = score
        )
    }

    private fun subjectPromptFor(question: Question): String {
        return when (question.person to question.number) {
            "1" to "Sing" -> "yo"
            "2" to "Sing" -> "tú"
            "3" to "Sing" -> "él / ella / usted"
            "1" to "Plur" -> "nosotros / nosotras"
            "2" to "Plur" -> "vosotros / vosotras"
            "3" to "Plur" -> "ellos / ellas / ustedes"
            else -> "${question.person} ${question.number}"
        }
    }

    private fun tenseFor(question: Question): String {
        return if (currentLevelNum == QuestionRepository.RANDOM_LEVEL) {
            repository.getLevel(question.level).tense
        } else {
            currentLevelTense
        }
    }

    private fun showLevelEnd(awardDailyQuestCredit: Boolean = true) {
        savedStateHandle[KEY_PHASE] = "end"
        val finalLevelNum = currentLevelNum
        val finalScore = score
        val passed = finalScore >= GameConfig.PASS_THRESHOLD

        levelEndJob?.cancel()
        levelEndJob = viewModelScope.launch {
            if (finalLevelNum == QuestionRepository.RANDOM_LEVEL) {
                val current = dao.getByLevel(finalLevelNum)
                if (current != null) {
                    dao.upsert(
                        current.copy(
                            bestScore = maxOf(current.bestScore, finalScore),
                            successfulCompletions = current.successfulCompletions + if (passed) 1 else 0,
                            attemptCount = current.attemptCount + 1
                        )
                    )
                }
            } else if (passed) {
                val current = dao.getByLevel(finalLevelNum)
                if (current != null) {
                    val newBest = maxOf(current.bestScore, finalScore)
                    dao.upsert(
                        current.copy(
                            completed = true,
                            bestScore = newBest,
                            successfulCompletions = current.successfulCompletions + 1,
                            attemptCount = current.attemptCount + 1
                        )
                    )
                }
                if (finalLevelNum < GameConfig.MAX_STANDARD_LEVEL) {
                    val next = dao.getByLevel(finalLevelNum + 1)
                    if (next != null && !next.unlocked) {
                        dao.upsert(next.copy(unlocked = true))
                    }
                }
            } else {
                val current = dao.getByLevel(finalLevelNum)
                if (current != null) {
                    dao.upsert(
                        current.copy(
                            bestScore = maxOf(current.bestScore, finalScore),
                            attemptCount = current.attemptCount + 1
                        )
                    )
                }
            }
            if (awardDailyQuestCredit) {
                dailyQuestRepository?.onRunCompleted(finalLevelNum)
                savedStateHandle[KEY_DAILY_QUEST_RUN_CREDITED] = true
            }
        }

        _uiState.value = GameUiState.LevelEnd(
            levelNum = currentLevelNum,
            score = score,
            totalQuestions = questions.size,
            passed = passed,
            incorrectAnswers = incorrectAnswers.toList()
        )
    }

    fun clearGameState() {
        autoAdvanceJob?.cancel()
        levelEndJob?.cancel()
        savedStateHandle.remove<Int>(KEY_LEVEL_NUM)
        savedStateHandle.remove<Int>(KEY_REQUESTED_LEVEL_NUM)
        savedStateHandle.remove<ArrayList<String>>(KEY_QUESTION_IDS)
        savedStateHandle.remove<String>(KEY_PHASE)
        savedStateHandle.remove<Int>(KEY_QUESTION_INDEX)
        savedStateHandle.remove<Int>(KEY_SCORE)
        savedStateHandle.remove<Int>(KEY_ATTEMPT_NUMBER)
        savedStateHandle.remove<String>(KEY_INPUT_TEXT)
        savedStateHandle.remove<String>(KEY_INCORRECT_JSON)
        savedStateHandle.remove<String>(KEY_CURRENT_INCORRECT_ATTEMPTS_JSON)
        savedStateHandle.remove<Boolean>(KEY_DAILY_QUEST_RUN_CREDITED)
    }

    private fun serializeIncorrect(records: List<IncorrectRecord>): String {
        return Gson().toJson(records)
    }

    private fun deserializeIncorrect(json: String?): MutableList<IncorrectRecord> {
        if (json.isNullOrEmpty() || json == "[]") return mutableListOf()
        val jsonArray = JsonParser.parseString(json).asJsonArray
        return jsonArray.map { element ->
            val obj = element.asJsonObject
            val legacyUserAnswer = obj.get("userAnswer")?.takeIf { !it.isJsonNull }?.asString
            val userAnswers = obj.getAsJsonArray("userAnswers")
                ?.map { answerElement -> answerElement.asString }
                ?.takeIf { it.isNotEmpty() }
                ?: legacyUserAnswer?.let(::listOf)
                ?: emptyList()

            IncorrectRecord(
                questionId = obj.get("questionId").asString,
                template = obj.get("template").asString,
                infinitive = obj.get("infinitive").asString,
                userAnswers = userAnswers,
                correctAnswer = obj.get("correctAnswer").asString
            )
        }.toMutableList()
    }

    private fun serializeStringList(values: List<String>): String {
        return Gson().toJson(values)
    }

    private fun deserializeStringList(json: String?): List<String> {
        if (json.isNullOrEmpty() || json == "[]") return emptyList()
        val type = object : TypeToken<List<String>>() {}.type
        return Gson().fromJson<List<String>>(json, type)
    }
}
