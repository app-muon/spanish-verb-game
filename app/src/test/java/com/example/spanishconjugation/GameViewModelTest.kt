package com.example.spanishconjugation

import androidx.lifecycle.SavedStateHandle
import com.example.spanishconjugation.config.GameConfig
import com.example.spanishconjugation.data.local.LevelProgress
import com.example.spanishconjugation.data.local.LevelProgressDao
import com.example.spanishconjugation.data.model.Level
import com.example.spanishconjugation.data.model.Question
import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.viewmodel.FeedbackState
import com.example.spanishconjugation.viewmodel.GameUiState
import com.example.spanishconjugation.viewmodel.GameViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeDao: FakeLevelProgressDao
    private lateinit var fakeRepository: FakeQuestionRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeDao = FakeLevelProgressDao()
        fakeRepository = FakeQuestionRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(handle: SavedStateHandle = SavedStateHandle()): GameViewModel {
        return GameViewModel(fakeDao, fakeRepository, handle)
    }

    private fun startLevelSync(vm: GameViewModel, levelNum: Int) {
        vm.startLevel(levelNum)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun startLevel_showsIntro() {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        val state = vm.uiState.value
        assertTrue("Expected LevelIntro, got $state", state is GameUiState.LevelIntro)
        assertEquals(1, (state as GameUiState.LevelIntro).levelNum)
    }

    @Test
    fun beginQuestions_showsFirstQuestion() {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()
        val state = vm.uiState.value
        assertTrue("Expected Questioning, got $state", state is GameUiState.Questioning)
        val q = state as GameUiState.Questioning
        assertEquals(1, q.questionIndex)
        assertEquals(GameConfig.QUESTIONS_PER_ATTEMPT, q.totalQuestions)
        assertEquals("él / ella / usted", q.subjectPrompt)
        assertEquals(1, q.attemptNumber)
        assertEquals(0, q.score)
    }

    @Test
    fun randomLevel_showsRandomIntroAndDrawsFromUnlockedLevels() {
        fakeDao.levels[0] = LevelProgress(0, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[1] = LevelProgress(1, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[2] = LevelProgress(2, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[3] = LevelProgress(3, unlocked = false, completed = false, bestScore = 0)

        val vm = createViewModel()
        startLevelSync(vm, QuestionRepository.RANDOM_LEVEL)

        val intro = vm.uiState.value
        assertTrue("Expected LevelIntro, got $intro", intro is GameUiState.LevelIntro)
        assertEquals("Random", (intro as GameUiState.LevelIntro).name)

        vm.beginQuestions()
        assertEquals(GameConfig.QUESTIONS_PER_ATTEMPT, fakeRepository.lastDrawnQuestions.size)
        assertTrue(fakeRepository.lastDrawnQuestions.all { it.id.startsWith("l01_") || it.id.startsWith("l02_") })
    }

    @Test
    fun randomUnlockedLevel_showsChosenLevelIntroAndDrawsItsQuestions() {
        fakeDao.levels[1] = LevelProgress(1, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[2] = LevelProgress(2, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[3] = LevelProgress(3, unlocked = false, completed = false, bestScore = 0)
        fakeRepository.forcedRandomUnlockedLevel = 2

        val vm = createViewModel()
        startLevelSync(vm, QuestionRepository.RANDOM_STANDARD_LEVEL)

        val intro = vm.uiState.value
        assertTrue("Expected LevelIntro, got $intro", intro is GameUiState.LevelIntro)
        assertEquals(2, (intro as GameUiState.LevelIntro).levelNum)
        assertEquals("Level 2", intro.name)

        vm.beginQuestions()
        assertEquals(GameConfig.QUESTIONS_PER_ATTEMPT, fakeRepository.lastDrawnQuestions.size)
        assertTrue(fakeRepository.lastDrawnQuestions.all { it.id.startsWith("l02_") })
    }

    @Test
    fun randomUnlockedLevel_pass_updatesChosenLevelProgress() = runTest {
        fakeDao.levels[1] = LevelProgress(1, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[2] = LevelProgress(2, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[3] = LevelProgress(3, unlocked = false, completed = false, bestScore = 0)
        fakeRepository.forcedRandomUnlockedLevel = 2

        val vm = createViewModel()
        startLevelSync(vm, QuestionRepository.RANDOM_STANDARD_LEVEL)
        vm.beginQuestions()

        repeat(GameConfig.QUESTIONS_PER_ATTEMPT) {
            val state = vm.uiState.value
            if (state is GameUiState.Questioning) {
                val question = fakeRepository.lastDrawnQuestions[state.questionIndex - 1]
                vm.submitAnswer(question.answer)
                advanceUntilIdle()
                if (vm.uiState.value is GameUiState.ShowingResult) {
                    vm.advanceFromResult()
                }
            }
        }

        advanceUntilIdle()

        val endState = vm.uiState.value
        assertTrue("Expected LevelEnd, got $endState", endState is GameUiState.LevelEnd)
        assertEquals(2, (endState as GameUiState.LevelEnd).levelNum)
        assertTrue(endState.passed)
        assertTrue(endState.nextLevelUnlocked)
        assertTrue(fakeDao.levels[2]!!.completed)
        assertTrue(fakeDao.levels[3]!!.unlocked)
        assertEquals(1, fakeDao.levels[2]!!.successfulCompletions)
        assertEquals(1, fakeDao.levels[2]!!.attemptCount)
    }

    @Test
    fun randomUnlockedLevel_restore_keepsChosenLevel() = runTest {
        fakeDao.levels[1] = LevelProgress(1, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[2] = LevelProgress(2, unlocked = true, completed = false, bestScore = 0)
        fakeRepository.forcedRandomUnlockedLevel = 2

        val handle = SavedStateHandle()
        val vm1 = createViewModel(handle)
        startLevelSync(vm1, QuestionRepository.RANDOM_STANDARD_LEVEL)
        vm1.beginQuestions()
        vm1.submitAnswer("habla")
        advanceUntilIdle()

        fakeRepository.forcedRandomUnlockedLevel = 1

        val vm2 = createViewModel(handle)
        startLevelSync(vm2, QuestionRepository.RANDOM_STANDARD_LEVEL)
        val state = vm2.uiState.value
        assertTrue("Expected ShowingResult after restore, got $state", state is GameUiState.ShowingResult)
        assertTrue(fakeRepository.lastDrawnQuestions.all { it.id.startsWith("l02_") })
    }

    @Test
    fun correctFirstAttempt_incrementsScore() {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()
        vm.submitAnswer("habla")
        val state = vm.uiState.value
        assertTrue("Expected ShowingResult, got $state", state is GameUiState.ShowingResult)
    }

    @Test
    fun wrongFirstAttempt_movesToAttempt2() {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()
        vm.submitAnswer("wrong")
        val state = vm.uiState.value as GameUiState.Questioning
        assertEquals(FeedbackState.WRONG_FIRST, state.feedback)
        assertEquals(1, state.attemptNumber)
        assertEquals(0, state.score)
        assertEquals("wrong", state.userInput)
    }

    @Test
    fun wrongFirstAttempt_delaysResetBeforeAttempt2() = runTest {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()

        vm.submitAnswer("wrong")
        advanceTimeBy(699)

        var state = vm.uiState.value as GameUiState.Questioning
        assertEquals(FeedbackState.WRONG_FIRST, state.feedback)
        assertEquals(1, state.attemptNumber)
        assertEquals("wrong", state.userInput)

        advanceTimeBy(1)
        advanceUntilIdle()

        state = vm.uiState.value as GameUiState.Questioning
        assertEquals(FeedbackState.NONE, state.feedback)
        assertEquals(2, state.attemptNumber)
        assertEquals("", state.userInput)
    }

    @Test
    fun correctSecondAttempt_incrementsScore() {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()
        vm.submitAnswer("wrong")
        testDispatcher.scheduler.advanceTimeBy(GameConfig.FIRST_WRONG_DELAY_MS)
        testDispatcher.scheduler.advanceUntilIdle()
        vm.submitAnswer("habla")
        val state = vm.uiState.value
        assertTrue("Expected ShowingResult, got $state", state is GameUiState.ShowingResult)
    }

    @Test
    fun resultAfterCorrectSecondAttempt_containsFirstIncorrectAnswer() = runTest {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()

        vm.submitAnswer("hablo")
        advanceTimeBy(GameConfig.FIRST_WRONG_DELAY_MS)
        advanceUntilIdle()
        vm.submitAnswer("habla")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue("Expected ShowingResult, got $state", state is GameUiState.ShowingResult)
        assertEquals(listOf("hablo"), (state as GameUiState.ShowingResult).incorrectAttempts)
    }

    @Test
    fun wrongSecondAttempt_noScore_recordsIncorrect() {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()
        vm.submitAnswer("wrong1")
        testDispatcher.scheduler.advanceTimeBy(GameConfig.FIRST_WRONG_DELAY_MS)
        testDispatcher.scheduler.advanceUntilIdle()
        vm.submitAnswer("wrong2")
        val state = vm.uiState.value as GameUiState.Questioning
        assertEquals(FeedbackState.WRONG_SECOND, state.feedback)
        assertEquals(0, state.score)
    }

    @Test
    fun resultAfterWrongSecondAttempt_containsBothIncorrectAnswers() = runTest {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()

        vm.submitAnswer("hablo")
        advanceTimeBy(GameConfig.FIRST_WRONG_DELAY_MS)
        advanceUntilIdle()
        vm.submitAnswer("como")
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue("Expected ShowingResult, got $state", state is GameUiState.ShowingResult)
        assertEquals(listOf("hablo", "como"), (state as GameUiState.ShowingResult).incorrectAttempts)
    }

    @Test
    fun savedState_restoresLevel() {
        val handle = SavedStateHandle()
        val vm1 = createViewModel(handle)
        startLevelSync(vm1, 1)
        vm1.beginQuestions()
        vm1.submitAnswer("habla") // correct, score = 1

        // Simulate process death: create new VM with same handle
        val vm2 = createViewModel(handle)
        startLevelSync(vm2, 1)
        val state = vm2.uiState.value
        assertTrue("Expected ShowingResult after restore, got $state", state is GameUiState.ShowingResult)
    }

    @Test
    fun savedState_mismatchedLevel_startsFresh() {
        val handle = SavedStateHandle()
        val vm1 = createViewModel(handle)
        startLevelSync(vm1, 1)
        vm1.beginQuestions()

        // Start level 2 with same handle — should clear and start fresh
        val vm2 = createViewModel(handle)
        startLevelSync(vm2, 2)
        val state = vm2.uiState.value
        assertTrue("Expected LevelIntro for level 2, got $state", state is GameUiState.LevelIntro)
        assertEquals(2, (state as GameUiState.LevelIntro).levelNum)
    }

    @Test
    fun clearGameState_removesAllKeys() {
        val handle = SavedStateHandle()
        val vm = createViewModel(handle)
        startLevelSync(vm, 1)
        vm.beginQuestions()

        // Keys should be set
        assertNotNull(handle.get<String>("savedGameSessionJson"))

        vm.clearGameState()

        // Keys should be cleared
        assertNull(handle.get<String>("savedGameSessionJson"))
    }

    @Test
    fun passLevel_updatesDao() = runTest {
        fakeDao.levels[1] = LevelProgress(1, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[2] = LevelProgress(2, unlocked = false, completed = false, bestScore = 0)

        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()

        // Answer all questions correctly to get a perfect score
        repeat(GameConfig.QUESTIONS_PER_ATTEMPT) {
            val state = vm.uiState.value
            if (state is GameUiState.Questioning) {
                val question = fakeRepository.lastDrawnQuestions[state.questionIndex - 1]
                vm.submitAnswer(question.answer)
                advanceUntilIdle() // let delay + showResult run
                if (vm.uiState.value is GameUiState.ShowingResult) {
                    vm.advanceFromResult()
                }
            }
        }

        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue("Expected LevelEnd, got $state", state is GameUiState.LevelEnd)
        val endState = state as GameUiState.LevelEnd
        assertTrue(endState.passed)
        assertEquals(GameConfig.QUESTIONS_PER_ATTEMPT, endState.score)
        assertTrue(endState.nextLevelUnlocked)

        // DAO should reflect completion
        advanceUntilIdle()
        assertTrue(fakeDao.levels[1]!!.completed)
        assertTrue(fakeDao.levels[2]!!.unlocked)
        assertEquals(1, fakeDao.levels[1]!!.successfulCompletions)
        assertEquals(1, fakeDao.levels[1]!!.attemptCount)
    }

    @Test
    fun failLevel_doesNotUnlockNext() = runTest {
        fakeDao.levels[1] = LevelProgress(1, unlocked = true, completed = false, bestScore = 0)
        fakeDao.levels[2] = LevelProgress(2, unlocked = false, completed = false, bestScore = 0)

        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()

        // Answer all questions wrong (score = 0)
        repeat(GameConfig.QUESTIONS_PER_ATTEMPT) {
            val state = vm.uiState.value
            if (state is GameUiState.Questioning) {
                vm.submitAnswer("wrong1")
                advanceTimeBy(GameConfig.FIRST_WRONG_DELAY_MS)
                advanceUntilIdle()
                vm.submitAnswer("wrong2")
                advanceUntilIdle()
                if (vm.uiState.value is GameUiState.ShowingResult) {
                    vm.advanceFromResult()
                }
            }
        }

        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue("Expected LevelEnd, got $state", state is GameUiState.LevelEnd)
        assertFalse((state as GameUiState.LevelEnd).passed)
        assertFalse(state.nextLevelUnlocked)
        assertFalse(fakeDao.levels[2]!!.unlocked)
        assertEquals(0, fakeDao.levels[1]!!.successfulCompletions)
        assertEquals(1, fakeDao.levels[1]!!.attemptCount)
    }

    @Test
    fun replayPassedLevel_doesNotReportNextLevelUnlockedWhenItWasAlreadyUnlocked() = runTest {
        fakeDao.levels[1] = LevelProgress(1, unlocked = true, completed = true, bestScore = 30)
        fakeDao.levels[2] = LevelProgress(2, unlocked = true, completed = false, bestScore = 0)

        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()

        repeat(GameConfig.QUESTIONS_PER_ATTEMPT) {
            val state = vm.uiState.value
            if (state is GameUiState.Questioning) {
                val question = fakeRepository.lastDrawnQuestions[state.questionIndex - 1]
                vm.submitAnswer(question.answer)
                advanceUntilIdle()
                if (vm.uiState.value is GameUiState.ShowingResult) {
                    vm.advanceFromResult()
                }
            }
        }

        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue("Expected LevelEnd, got $state", state is GameUiState.LevelEnd)
        assertFalse((state as GameUiState.LevelEnd).nextLevelUnlocked)
    }

    @Test
    fun levelEnd_includesAllIncorrectAnswersForMissedQuestion() = runTest {
        val vm = createViewModel()
        startLevelSync(vm, 1)
        vm.beginQuestions()

        vm.submitAnswer("wrong1")
        advanceTimeBy(GameConfig.FIRST_WRONG_DELAY_MS)
        advanceUntilIdle()
        vm.submitAnswer("wrong2")
        advanceUntilIdle()

        assertTrue(vm.uiState.value is GameUiState.ShowingResult)
        vm.advanceFromResult()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue("Expected Questioning, got $state", state is GameUiState.Questioning)

        repeat(GameConfig.QUESTIONS_PER_ATTEMPT - 1) {
            val questionState = vm.uiState.value as GameUiState.Questioning
            val question = fakeRepository.lastDrawnQuestions[questionState.questionIndex - 1]
            vm.submitAnswer(question.answer)
            advanceUntilIdle()
            if (vm.uiState.value is GameUiState.ShowingResult) {
                vm.advanceFromResult()
                advanceUntilIdle()
            }
        }

        val endState = vm.uiState.value
        assertTrue("Expected LevelEnd, got $endState", endState is GameUiState.LevelEnd)
        val incorrectAnswers = (endState as GameUiState.LevelEnd).incorrectAnswers
        assertEquals(1, incorrectAnswers.size)
        assertEquals(listOf("wrong1", "wrong2"), incorrectAnswers.single().userAnswers)
    }

    // -- Fakes --

    class FakeLevelProgressDao : LevelProgressDao {
        val levels = mutableMapOf<Int, LevelProgress>()
        private val _flow = MutableStateFlow<List<LevelProgress>>(emptyList())

        override fun getAll(): Flow<List<LevelProgress>> = _flow

        override suspend fun getByLevel(level: Int): LevelProgress? = levels[level]

        override suspend fun getUnlockedLevelNumbers(): List<Int> {
            return levels.values
                .filter { it.unlocked && it.level > 0 }
                .map { it.level }
                .sorted()
        }

        override suspend fun upsert(progress: LevelProgress) {
            levels[progress.level] = progress
            _flow.value = levels.values.toList()
        }

    }

    class FakeQuestionRepository : QuestionRepository() {
        var lastDrawnQuestions: List<Question> = emptyList()
        var forcedRandomUnlockedLevel: Int? = null

        override suspend fun preload() = Unit

        private fun makeQuestions(levelNum: Int): List<Question> {
            return (1..100).map { i ->
                Question(
                    id = "l%02d_%04d".format(levelNum, i),
                    infinitive = "hablar",
                    template = "Ella _______ espa\u00f1ol.",
                    answer = "habla",
                    sentenceEs = "Ella habla espa\u00f1ol.",
                    sentenceEn = "She speaks Spanish.",
                    person = "3",
                    number = "Sing"
                )
            }
        }

        override fun getLevels(): List<Level> {
            return (1..13).map { level ->
                Level(level, "Level $level", "Tense $level", "Grammar note $level", makeQuestions(level))
            }
        }

        override fun getLevel(levelNum: Int): Level {
            if (levelNum == QuestionRepository.RANDOM_STANDARD_LEVEL) {
                return Level(
                    levelNum,
                    "Random level",
                    "Unlocked Levels",
                    "Grammar note random level",
                    emptyList()
                )
            }
            if (levelNum == QuestionRepository.RANDOM_LEVEL) {
                return Level(
                    levelNum,
                    "Random",
                    "Mixed Practice",
                    "Grammar note random",
                    emptyList()
                )
            }
            return Level(levelNum, "Level $levelNum", "Tense $levelNum", "Grammar note $levelNum", makeQuestions(levelNum))
        }

        override fun getQuestionsForAttempt(levelNum: Int, unlockedLevels: List<Int>): List<Question> {
            lastDrawnQuestions = if (levelNum == QuestionRepository.RANDOM_LEVEL) {
                unlockedLevels.flatMap { makeQuestions(it).take(GameConfig.QUESTIONS_PER_ATTEMPT) }
                    .take(GameConfig.QUESTIONS_PER_ATTEMPT)
            } else {
                makeQuestions(levelNum).take(GameConfig.QUESTIONS_PER_ATTEMPT)
            }
            return lastDrawnQuestions
        }

        override fun chooseRandomUnlockedLevel(unlockedLevels: List<Int>): Int? {
            return forcedRandomUnlockedLevel ?: unlockedLevels.firstOrNull()
        }

        override fun getQuestionsByIds(ids: List<String>): List<Question> {
            val all = (1..13).flatMap { makeQuestions(it) }.associateBy { it.id }
            return ids.mapNotNull { all[it] }
        }
    }
}
