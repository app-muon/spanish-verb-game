package com.example.spanishconjugation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.data.local.LevelProgressDao
import com.example.spanishconjugation.data.local.LevelProgress
import com.example.spanishconjugation.data.model.Question
import com.google.gson.Gson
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
    val userAnswer: String,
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
        val template: String,
        val infinitive: String,
        val subjectPrompt: String,
        val userInput: String,
        val attemptNumber: Int,
        val feedback: FeedbackState,
        val score: Int
    ) : GameUiState()

    data class ShowingResult(
        val sentenceEs: String,
        val sentenceEn: String,
        val answer: String,
        val template: String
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
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow<GameUiState>(GameUiState.Loading)
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var questions: List<Question> = emptyList()
    private var currentIndex: Int = 0
    private var score: Int = 0
    private var attemptNumber: Int = 1
    private var currentLevelNum: Int = 0
    private var incorrectAnswers: MutableList<IncorrectRecord> = mutableListOf()
    private var autoAdvanceJob: Job? = null

    companion object {
        private const val KEY_LEVEL_NUM = "savedLevelNum"
        private const val KEY_QUESTION_IDS = "savedQuestionIds"
        private const val KEY_PHASE = "savedPhase"
        private const val KEY_QUESTION_INDEX = "savedQuestionIndex"
        private const val KEY_SCORE = "savedScore"
        private const val KEY_ATTEMPT_NUMBER = "savedAttemptNumber"
        private const val KEY_INPUT_TEXT = "savedInputText"
        private const val KEY_INCORRECT_JSON = "savedIncorrectAnswersJson"
    }

    fun startLevel(levelNum: Int) {
        val savedLevel = savedStateHandle.get<Int>(KEY_LEVEL_NUM)

        if (savedLevel != null && savedLevel == levelNum) {
            restoreState(levelNum)
        } else {
            clearGameState()
            initFreshLevel(levelNum)
        }
    }

    private fun initFreshLevel(levelNum: Int) {
        currentLevelNum = levelNum
        val level = repository.getLevel(levelNum)
        questions = repository.getQuestionsForAttempt(levelNum)
        currentIndex = 0
        score = 0
        attemptNumber = 1
        incorrectAnswers = mutableListOf()

        savedStateHandle[KEY_LEVEL_NUM] = levelNum
        savedStateHandle[KEY_QUESTION_IDS] = ArrayList(questions.map { it.id })
        savedStateHandle[KEY_PHASE] = "intro"
        savedStateHandle[KEY_QUESTION_INDEX] = 0
        savedStateHandle[KEY_SCORE] = 0
        savedStateHandle[KEY_ATTEMPT_NUMBER] = 1
        savedStateHandle[KEY_INPUT_TEXT] = ""
        savedStateHandle[KEY_INCORRECT_JSON] = "[]"

        _uiState.value = GameUiState.LevelIntro(
            levelNum = levelNum,
            name = level.name,
            tense = level.tense,
            grammarNote = level.grammarNote
        )
    }

    private fun restoreState(levelNum: Int) {
        currentLevelNum = levelNum
        val questionIds = savedStateHandle.get<ArrayList<String>>(KEY_QUESTION_IDS) ?: return initFreshLevel(levelNum)
        questions = repository.getQuestionsByIds(questionIds)
        if (questions.size != questionIds.size) return initFreshLevel(levelNum)

        currentIndex = savedStateHandle.get<Int>(KEY_QUESTION_INDEX) ?: 0
        score = savedStateHandle.get<Int>(KEY_SCORE) ?: 0
        attemptNumber = savedStateHandle.get<Int>(KEY_ATTEMPT_NUMBER) ?: 1
        incorrectAnswers = deserializeIncorrect(savedStateHandle.get<String>(KEY_INCORRECT_JSON))

        val phase = savedStateHandle.get<String>(KEY_PHASE) ?: "intro"
        val savedInput = savedStateHandle.get<String>(KEY_INPUT_TEXT) ?: ""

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
                        sentenceEs = q.sentenceEs,
                        sentenceEn = q.sentenceEn,
                        answer = q.answer,
                        template = q.template
                    )
                } else {
                    showLevelEnd()
                }
            }
            "end" -> showLevelEnd()
            else -> initFreshLevel(levelNum)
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
        if (currentIndex >= questions.size) return
        val question = questions[currentIndex]
        val isCorrect = userInput.trim().equals(question.answer, ignoreCase = true)

        autoAdvanceJob?.cancel()

        if (attemptNumber == 1) {
            if (isCorrect) {
                score++
                savedStateHandle[KEY_SCORE] = score
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.CORRECT_FIRST,
                    score = score
                ) ?: return

                autoAdvanceJob = viewModelScope.launch {
                    delay(1500)
                    showResult()
                }
            } else {
                attemptNumber = 2
                savedStateHandle[KEY_ATTEMPT_NUMBER] = 2
                savedStateHandle[KEY_INPUT_TEXT] = ""
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.WRONG_FIRST,
                    userInput = "",
                    attemptNumber = 2
                ) ?: return
            }
        } else {
            if (isCorrect) {
                score++
                savedStateHandle[KEY_SCORE] = score
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.CORRECT_SECOND,
                    score = score
                ) ?: return
            } else {
                incorrectAnswers.add(
                    IncorrectRecord(
                        questionId = question.id,
                        template = question.template,
                        infinitive = question.infinitive,
                        userAnswer = userInput.trim(),
                        correctAnswer = question.answer
                    )
                )
                savedStateHandle[KEY_INCORRECT_JSON] = serializeIncorrect(incorrectAnswers)
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.WRONG_SECOND
                ) ?: return
            }

            viewModelScope.launch {
                delay(1000)
                showResult()
            }
        }
    }

    private fun showResult() {
        if (currentIndex >= questions.size) return
        val q = questions[currentIndex]
        savedStateHandle[KEY_PHASE] = "result"
        _uiState.value = GameUiState.ShowingResult(
            sentenceEs = q.sentenceEs,
            sentenceEn = q.sentenceEn,
            answer = q.answer,
            template = q.template
        )
    }

    fun advanceFromResult() {
        autoAdvanceJob?.cancel()
        advanceToNextQuestion()
    }

    fun startAutoAdvanceFromResult() {
        autoAdvanceJob?.cancel()
        autoAdvanceJob = viewModelScope.launch {
            delay(4000)
            advanceToNextQuestion()
        }
    }

    private fun advanceToNextQuestion() {
        currentIndex++
        attemptNumber = 1
        savedStateHandle[KEY_QUESTION_INDEX] = currentIndex
        savedStateHandle[KEY_ATTEMPT_NUMBER] = 1
        savedStateHandle[KEY_INPUT_TEXT] = ""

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
            "2" to "Sing" -> "tú / usted"
            "3" to "Sing" -> "él / ella / usted"
            "1" to "Plur" -> "nosotros / nosotras"
            "2" to "Plur" -> "vosotros / vosotras"
            "3" to "Plur" -> "ellos / ellas / ustedes"
            else -> "${question.person} ${question.number}"
        }
    }

    private fun showLevelEnd() {
        savedStateHandle[KEY_PHASE] = "end"
        val passed = score >= 28

        viewModelScope.launch {
            if (passed) {
                val current = dao.getByLevel(currentLevelNum)
                if (current != null) {
                    val newBest = maxOf(current.bestScore, score)
                    dao.upsert(current.copy(completed = true, bestScore = newBest))
                }
                if (currentLevelNum < 13) {
                    val next = dao.getByLevel(currentLevelNum + 1)
                    if (next != null && !next.unlocked) {
                        dao.upsert(next.copy(unlocked = true))
                    }
                }
            } else {
                val current = dao.getByLevel(currentLevelNum)
                if (current != null && score > current.bestScore) {
                    dao.upsert(current.copy(bestScore = score))
                }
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
        savedStateHandle.remove<Int>(KEY_LEVEL_NUM)
        savedStateHandle.remove<ArrayList<String>>(KEY_QUESTION_IDS)
        savedStateHandle.remove<String>(KEY_PHASE)
        savedStateHandle.remove<Int>(KEY_QUESTION_INDEX)
        savedStateHandle.remove<Int>(KEY_SCORE)
        savedStateHandle.remove<Int>(KEY_ATTEMPT_NUMBER)
        savedStateHandle.remove<String>(KEY_INPUT_TEXT)
        savedStateHandle.remove<String>(KEY_INCORRECT_JSON)
    }

    private fun serializeIncorrect(records: List<IncorrectRecord>): String {
        return Gson().toJson(records)
    }

    private fun deserializeIncorrect(json: String?): MutableList<IncorrectRecord> {
        if (json.isNullOrEmpty() || json == "[]") return mutableListOf()
        val type = object : TypeToken<List<IncorrectRecord>>() {}.type
        return Gson().fromJson<List<IncorrectRecord>>(json, type).toMutableList()
    }
}
