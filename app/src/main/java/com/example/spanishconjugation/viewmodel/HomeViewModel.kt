package com.example.spanishconjugation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spanishconjugation.data.DailyQuestRepository
import com.example.spanishconjugation.data.DailyQuestUiState
import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.data.SettingsRepository
import com.example.spanishconjugation.data.local.LevelProgressDao
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LevelCardState(
    val level: Int,
    val name: String,
    val tense: String,
    val unlocked: Boolean,
    val completed: Boolean,
    val bestScore: Int
)

data class HomeUiState(
    val levels: List<LevelCardState> = emptyList()
)

class HomeViewModel(
    dao: LevelProgressDao,
    private val repository: QuestionRepository,
    private val dailyQuestRepository: DailyQuestRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            dailyQuestRepository.processDayBoundary()
        }
        viewModelScope.launch {
            settingsRepository.observeDailyQuestEnabled().collectLatest { enabled ->
                if (enabled) {
                    dailyQuestRepository.processDayBoundary()
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                dailyQuestRepository.processDayBoundary()
                delay(DAY_BOUNDARY_POLL_INTERVAL_MS)
            }
        }
    }

    val questState: StateFlow<DailyQuestUiState> = dailyQuestRepository.observeTodayQuestState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyQuestUiState.Loading)

    val uiState: StateFlow<HomeUiState> = dao.getAll()
        .map { progressList ->
            val levelMetadata = repository.getLevels()

            val randomProgress = progressList.firstOrNull { it.level == QuestionRepository.RANDOM_LEVEL }
            val randomCard = LevelCardState(
                level = QuestionRepository.RANDOM_LEVEL,
                name = "Random",
                tense = "Mixed Practice",
                unlocked = randomProgress?.unlocked ?: true,
                completed = (randomProgress?.bestScore ?: 0) > 0,
                bestScore = randomProgress?.bestScore ?: 0
            )

            val normalCards = progressList
                .filter { it.level > QuestionRepository.RANDOM_LEVEL }
                .mapNotNull { progress ->
                val meta = levelMetadata.find { it.level == progress.level } ?: return@mapNotNull null
                LevelCardState(
                    level = progress.level,
                    name = meta.name,
                    tense = meta.tense,
                    unlocked = progress.unlocked,
                    completed = progress.completed,
                    bestScore = progress.bestScore
                )
            }
            HomeUiState(levels = listOf(randomCard) + normalCards)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    companion object {
        private const val DAY_BOUNDARY_POLL_INTERVAL_MS = 60_000L
    }
}
