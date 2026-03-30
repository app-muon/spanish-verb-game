package com.example.spanishconjugation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.data.local.LevelProgressDao
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class LevelCardState(
    val level: Int,
    val name: String,
    val tense: String,
    val unlocked: Boolean,
    val completed: Boolean,
    val bestScore: Int,
    val isCurrent: Boolean
)

data class HomeUiState(
    val levels: List<LevelCardState> = emptyList()
)

class HomeViewModel(
    dao: LevelProgressDao,
    private val repository: QuestionRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = dao.getAll()
        .map { progressList ->
            val levelMetadata = repository.getLevels()
            val firstUncompletedUnlocked = progressList
                .filter { it.level > QuestionRepository.RANDOM_LEVEL }
                .firstOrNull { it.unlocked && !it.completed }
                ?.level

            val randomProgress = progressList.firstOrNull { it.level == QuestionRepository.RANDOM_LEVEL }
            val randomCard = LevelCardState(
                level = QuestionRepository.RANDOM_LEVEL,
                name = "Random",
                tense = "Mixed Practice",
                unlocked = randomProgress?.unlocked ?: true,
                completed = (randomProgress?.bestScore ?: 0) > 0,
                bestScore = randomProgress?.bestScore ?: 0,
                isCurrent = false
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
                    bestScore = progress.bestScore,
                    isCurrent = progress.level == firstUncompletedUnlocked
                )
            }
            HomeUiState(levels = listOf(randomCard) + normalCards)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())
}
