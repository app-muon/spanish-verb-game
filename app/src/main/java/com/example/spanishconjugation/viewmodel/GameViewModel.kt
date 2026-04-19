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

private enum class GamePhase {
    INTRO,
    QUESTIONING,
    RESULT,
    END
}

private data class GameSession(
    val requestedLevelNum: Int,
    val actualLevelNum: Int,
    val questionIds: List<String>,
    val phase: GamePhase,
    val questionIndex: Int,
    val score: Int,
    val attemptNumber: Int,
    val inputText: String,
    val incorrectAnswers: List<IncorrectRecord>,
    val currentIncorrectAttempts: List<String>,
    val nextLevelUnlocked: Boolean,
    val dailyQuestRunCredited: Boolean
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
        val questionId: String,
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
        val questionId: String,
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
        val nextLevelUnlocked: Boolean,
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
    private var currentLevelTense: String = ""
    private var currentSession: GameSession? = null
    private var autoAdvanceJob: Job? = null
    private var levelEndJob: Job? = null

    companion object {
        private const val KEY_SESSION_JSON = "savedGameSessionJson"
    }

    fun startLevel(levelNum: Int) {
        if (levelNum == QuestionRepository.RANDOM_STANDARD_LEVEL) {
            startRandomUnlockedLevel()
            return
        }

        startResolvedLevel(requestedLevelNum = levelNum, actualLevelNum = levelNum)
    }

    private fun startRandomUnlockedLevel() {
        val savedSession = loadSavedSession()

        if (
            savedSession?.requestedLevelNum == QuestionRepository.RANDOM_STANDARD_LEVEL &&
            savedSession.actualLevelNum > QuestionRepository.RANDOM_LEVEL
        ) {
            restoreState(savedSession)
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
        val savedSession = loadSavedSession()

        if (
            savedSession?.requestedLevelNum == requestedLevelNum &&
            savedSession.actualLevelNum == actualLevelNum
        ) {
            restoreState(savedSession)
        } else {
            clearGameState()
            initFreshLevel(requestedLevelNum, actualLevelNum)
        }
    }

    private fun initFreshLevel(requestedLevelNum: Int, actualLevelNum: Int) {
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
            persistSession(
                GameSession(
                    requestedLevelNum = requestedLevelNum,
                    actualLevelNum = actualLevelNum,
                    questionIds = questions.map { it.id },
                    phase = GamePhase.INTRO,
                    questionIndex = 0,
                    score = 0,
                    attemptNumber = 1,
                    inputText = "",
                    incorrectAnswers = emptyList(),
                    currentIncorrectAttempts = emptyList(),
                    nextLevelUnlocked = false,
                    dailyQuestRunCredited = false
                )
            )

            _uiState.value = GameUiState.LevelIntro(
                levelNum = actualLevelNum,
                name = level.name,
                tense = level.tense,
                grammarNote = level.grammarNote
            )
        }
    }

    private fun restoreState(session: GameSession) {
        currentSession = session
        _uiState.value = GameUiState.Loading

        viewModelScope.launch {
            repository.preload()
            currentLevelTense = repository.getLevel(session.actualLevelNum).tense
            questions = repository.getQuestionsByIds(session.questionIds)
            if (questions.size != session.questionIds.size) {
                initFreshLevel(session.requestedLevelNum, session.actualLevelNum)
                return@launch
            }

            when (session.phase) {
                GamePhase.INTRO -> {
                    val level = repository.getLevel(session.actualLevelNum)
                    _uiState.value = GameUiState.LevelIntro(
                        levelNum = session.actualLevelNum,
                        name = level.name,
                        tense = level.tense,
                        grammarNote = level.grammarNote
                    )
                }
                GamePhase.QUESTIONING -> {
                    if (session.questionIndex < questions.size) {
                        val q = questions[session.questionIndex]
                        _uiState.value = GameUiState.Questioning(
                            questionIndex = session.questionIndex + 1,
                            questionId = q.id,
                            totalQuestions = questions.size,
                            tense = tenseFor(q),
                            template = q.template,
                            infinitive = q.infinitive,
                            subjectPrompt = subjectPromptFor(q),
                            userInput = session.inputText,
                            attemptNumber = session.attemptNumber,
                            feedback = FeedbackState.NONE,
                            score = session.score
                        )
                    } else {
                        showLevelEnd()
                    }
                }
                GamePhase.RESULT -> {
                    if (session.questionIndex < questions.size) {
                        val q = questions[session.questionIndex]
                        _uiState.value = GameUiState.ShowingResult(
                            questionIndex = session.questionIndex + 1,
                            questionId = q.id,
                            totalQuestions = questions.size,
                            tense = tenseFor(q),
                            template = q.template,
                            infinitive = q.infinitive,
                            subjectPrompt = subjectPromptFor(q),
                            sentenceEs = q.sentenceEs,
                            sentenceEn = q.sentenceEn,
                            answer = q.answer,
                            incorrectAttempts = session.currentIncorrectAttempts,
                            score = session.score
                        )
                    } else {
                        showLevelEnd()
                    }
                }
                GamePhase.END -> showLevelEnd(
                    awardDailyQuestCredit = !session.dailyQuestRunCredited,
                    restoredNextLevelUnlocked = session.nextLevelUnlocked
                )
            }
        }
    }

    fun beginQuestions() {
        val session = currentSession ?: return
        if (questions.isEmpty()) return
        persistSession(
            session.copy(
                phase = GamePhase.QUESTIONING,
                questionIndex = 0,
                attemptNumber = 1,
                inputText = "",
                currentIncorrectAttempts = emptyList(),
                dailyQuestRunCredited = false
            )
        )
        showCurrentQuestion("")
    }

    fun updateInput(text: String) {
        updateSession { it.copy(inputText = text) }
        val current = _uiState.value
        if (current is GameUiState.Questioning) {
            _uiState.value = current.copy(userInput = text)
        }
    }

    fun submitAnswer(userInput: String) {
        val currentState = _uiState.value as? GameUiState.Questioning ?: return
        if (currentState.feedback != FeedbackState.NONE) return
        val session = currentSession ?: return
        if (session.questionIndex >= questions.size) return
        val question = questions[session.questionIndex]
        val isCorrect = userInput.trim().equals(question.answer, ignoreCase = true)

        autoAdvanceJob?.cancel()

        if (session.attemptNumber == 1) {
            if (isCorrect) {
                val newScore = session.score + 1
                persistSession(
                    session.copy(
                        score = newScore,
                        currentIncorrectAttempts = emptyList()
                    )
                )
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.CORRECT_FIRST,
                    score = newScore
                ) ?: return
                showResult()
            } else {
                persistSession(
                    session.copy(
                        currentIncorrectAttempts = listOf(userInput.trim()),
                        inputText = userInput.trim()
                    )
                )
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.WRONG_FIRST,
                    userInput = userInput.trim()
                ) ?: return

                autoAdvanceJob = viewModelScope.launch {
                    delay(GameConfig.FIRST_WRONG_DELAY_MS)
                    updateSession {
                        it.copy(
                            attemptNumber = 2,
                            inputText = ""
                        )
                    }
                    _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                        userInput = "",
                        attemptNumber = 2,
                        feedback = FeedbackState.NONE
                    ) ?: return@launch
                }
            }
        } else {
            if (isCorrect) {
                val newScore = session.score + 1
                persistSession(session.copy(score = newScore))
                _uiState.value = (uiState.value as? GameUiState.Questioning)?.copy(
                    feedback = FeedbackState.CORRECT_SECOND,
                    score = newScore
                ) ?: return
                showResult()
            } else {
                val currentIncorrectAttempts = session.currentIncorrectAttempts + userInput.trim()
                val updatedIncorrectAnswers = session.incorrectAnswers + listOf(
                    IncorrectRecord(
                        questionId = question.id,
                        template = question.template,
                        infinitive = question.infinitive,
                        userAnswers = currentIncorrectAttempts,
                        correctAnswer = question.answer
                    )
                )
                persistSession(
                    session.copy(
                        currentIncorrectAttempts = currentIncorrectAttempts,
                        incorrectAnswers = updatedIncorrectAnswers
                    )
                )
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
        val session = currentSession ?: return
        if (session.questionIndex >= questions.size) return
        val q = questions[session.questionIndex]
        persistSession(session.copy(phase = GamePhase.RESULT))
        _uiState.value = GameUiState.ShowingResult(
            questionIndex = session.questionIndex + 1,
            questionId = q.id,
            totalQuestions = questions.size,
            tense = tenseFor(q),
            template = q.template,
            infinitive = q.infinitive,
            subjectPrompt = subjectPromptFor(q),
            sentenceEs = q.sentenceEs,
            sentenceEn = q.sentenceEn,
            answer = q.answer,
            incorrectAttempts = session.currentIncorrectAttempts,
            score = session.score
        )
    }

    fun advanceFromResult() {
        autoAdvanceJob?.cancel()
        advanceToNextQuestion()
    }

    private fun advanceToNextQuestion() {
        val session = currentSession ?: return
        val nextIndex = session.questionIndex + 1
        persistSession(
            session.copy(
                questionIndex = nextIndex,
                attemptNumber = 1,
                inputText = "",
                currentIncorrectAttempts = emptyList(),
                phase = if (nextIndex >= questions.size) GamePhase.END else GamePhase.QUESTIONING
            )
        )

        if (nextIndex >= questions.size) {
            showLevelEnd()
        } else {
            showCurrentQuestion("")
        }
    }

    private fun showCurrentQuestion(input: String) {
        val session = currentSession ?: return
        val q = questions[session.questionIndex]
        _uiState.value = GameUiState.Questioning(
            questionIndex = session.questionIndex + 1,
            questionId = q.id,
            totalQuestions = questions.size,
            tense = tenseFor(q),
            template = q.template,
            infinitive = q.infinitive,
            subjectPrompt = subjectPromptFor(q),
            userInput = input,
            attemptNumber = session.attemptNumber,
            feedback = FeedbackState.NONE,
            score = session.score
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
        return if (currentSession?.actualLevelNum == QuestionRepository.RANDOM_LEVEL) {
            repository.getLevel(question.level).tense
        } else {
            currentLevelTense
        }
    }

    private fun showLevelEnd(
        awardDailyQuestCredit: Boolean = true,
        restoredNextLevelUnlocked: Boolean? = null
    ) {
        val session = currentSession ?: return
        val finalLevelNum = session.actualLevelNum
        val finalScore = session.score
        val passed = finalScore >= GameConfig.PASS_THRESHOLD
        persistSession(session.copy(phase = GamePhase.END))

        levelEndJob?.cancel()
        levelEndJob = viewModelScope.launch {
            val nextLevelUnlocked = restoredNextLevelUnlocked ?: (
                passed &&
                    finalLevelNum in 1 until GameConfig.MAX_STANDARD_LEVEL &&
                    dao.getByLevel(finalLevelNum + 1)?.unlocked == false
                )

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
            updateSession {
                it.copy(
                    phase = GamePhase.END,
                    nextLevelUnlocked = nextLevelUnlocked,
                    dailyQuestRunCredited = it.dailyQuestRunCredited || awardDailyQuestCredit
                )
            }
            if (awardDailyQuestCredit) {
                dailyQuestRepository?.onRunCompleted(finalLevelNum)
            }

            _uiState.value = GameUiState.LevelEnd(
                levelNum = finalLevelNum,
                score = finalScore,
                totalQuestions = questions.size,
                passed = passed,
                nextLevelUnlocked = nextLevelUnlocked,
                incorrectAnswers = currentSession?.incorrectAnswers.orEmpty()
            )
        }
    }

    fun clearGameState() {
        autoAdvanceJob?.cancel()
        levelEndJob?.cancel()
        currentSession = null
        savedStateHandle.remove<String>(KEY_SESSION_JSON)
    }

    private fun persistSession(session: GameSession) {
        currentSession = session
        savedStateHandle[KEY_SESSION_JSON] = Gson().toJson(session)
    }

    private fun updateSession(transform: (GameSession) -> GameSession) {
        val session = currentSession ?: return
        persistSession(transform(session))
    }

    private fun loadSavedSession(): GameSession? {
        val json = savedStateHandle.get<String>(KEY_SESSION_JSON) ?: return null
        return Gson().fromJson(json, GameSession::class.java)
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
