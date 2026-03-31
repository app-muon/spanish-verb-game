package com.example.spanishconjugation.data

import com.example.spanishconjugation.config.QuestConfig
import com.example.spanishconjugation.data.local.DailyQuestDao
import com.example.spanishconjugation.data.local.DailyQuestEntity
import com.example.spanishconjugation.data.local.DailyQuestType
import com.example.spanishconjugation.data.local.LevelProgressDao
import com.example.spanishconjugation.data.local.QuestStatus
import com.example.spanishconjugation.data.local.StreakStateEntity
import com.example.spanishconjugation.util.AppClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import kotlin.random.Random

sealed class DailyQuestUiState {
    data object Disabled : DailyQuestUiState()
    data object Loading : DailyQuestUiState()
    data class Active(
        val questDescription: String,
        val progressCount: Int,
        val targetCount: Int,
        val isCompleted: Boolean,
        val isRecoveryQuest: Boolean,
        val currentStreak: Int,
        val isAtRisk: Boolean,
        val streakJustLost: Boolean
    ) : DailyQuestUiState()
}

class DailyQuestRepository(
    private val dailyQuestDao: DailyQuestDao,
    private val levelProgressDao: LevelProgressDao,
    private val questionRepository: QuestionRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: AppClock
) {

    fun observeTodayQuestState(): Flow<DailyQuestUiState> {
        return observeCurrentDate().flatMapLatest { today ->
            combine(
                dailyQuestDao.observeQuestForDate(today),
                dailyQuestDao.observeStreakState(),
                settingsRepository.observeDailyQuestEnabled()
            ) { quest, streak, enabled ->
                if (!enabled) return@combine DailyQuestUiState.Disabled
                if (quest == null) return@combine DailyQuestUiState.Loading

                val streakState = streak ?: StreakStateEntity(
                    id = 0, currentStreak = 0,
                    lastCompletedDate = null, recoveryPendingFromDate = null
                )

                val description = buildQuestDescription(quest)
                val streakJustLost = streakState.streakLostOnDate == LocalDate.parse(today)
                    .minusDays(1)
                    .toString()

                DailyQuestUiState.Active(
                    questDescription = description,
                    progressCount = quest.progressCount,
                    targetCount = quest.targetCount,
                    isCompleted = quest.status == QuestStatus.COMPLETED.name,
                    isRecoveryQuest = quest.isRecoveryQuest,
                    currentStreak = streakState.currentStreak,
                    isAtRisk = quest.isRecoveryQuest && quest.status != QuestStatus.COMPLETED.name,
                    streakJustLost = streakJustLost
                )
            }
        }
    }

    suspend fun processDayBoundary() {
        if (!settingsRepository.isDailyQuestEnabled()) return

        val mostRecent = dailyQuestDao.getMostRecentQuest()
        val today = clock.today()

        if (mostRecent == null) {
            initializeStreak()
            generateAndSaveQuest(today, isRecovery = false)
            return
        }

        val lastDate = LocalDate.parse(mostRecent.date)
        if (lastDate == today) return

        var streakState = getOrCreateStreakState()

        if (mostRecent.status != QuestStatus.COMPLETED.name) {
            dailyQuestDao.upsert(mostRecent.copy(status = QuestStatus.MISSED.name))
            streakState = processMiss(streakState, mostRecent.isRecoveryQuest, lastDate)
        }

        var currentDate = lastDate.plusDays(1)
        while (currentDate <= today) {
            if (currentDate == today) {
                val isRecovery = streakState.recoveryPendingFromDate != null
                generateAndSaveQuest(today, isRecovery = isRecovery)
            } else {
                val questForDay = dailyQuestDao.getQuestForDate(currentDate.toString())
                if (questForDay != null && questForDay.status != QuestStatus.COMPLETED.name) {
                    dailyQuestDao.upsert(questForDay.copy(status = QuestStatus.MISSED.name))
                    streakState = processMiss(streakState, questForDay.isRecoveryQuest, currentDate)
                } else if (questForDay == null) {
                    streakState = if (streakState.recoveryPendingFromDate != null) {
                        StreakStateEntity(
                            id = 0, currentStreak = 0,
                            lastCompletedDate = streakState.lastCompletedDate,
                            recoveryPendingFromDate = null,
                            streakLostOnDate = currentDate.toString()
                        )
                    } else {
                        streakState.copy(
                            recoveryPendingFromDate = currentDate.toString(),
                            streakLostOnDate = null
                        )
                    }
                    dailyQuestDao.upsertStreakState(streakState)
                }
            }
            currentDate = currentDate.plusDays(1)
        }
    }

    suspend fun onRunCompleted(levelNum: Int) {
        if (!settingsRepository.isDailyQuestEnabled()) return

        val today = clock.today().toString()
        val quest = dailyQuestDao.getQuestForDate(today) ?: return
        if (quest.status == QuestStatus.COMPLETED.name) return

        val counts = when (quest.type) {
            DailyQuestType.COMPLETE_N_LEVELS.name -> true
            DailyQuestType.COMPLETE_SPECIFIC_LEVEL.name -> levelNum == quest.targetLevelId
            DailyQuestType.COMPLETE_RANDOM_RUN.name -> levelNum == QuestionRepository.RANDOM_LEVEL
            else -> false
        }
        if (!counts) return

        val newProgress = quest.progressCount + 1
        val completed = newProgress >= quest.targetCount
        val newStatus = if (completed) QuestStatus.COMPLETED.name
        else if (quest.status == QuestStatus.NOT_STARTED.name) QuestStatus.IN_PROGRESS.name
        else quest.status

        dailyQuestDao.upsert(quest.copy(progressCount = newProgress, status = newStatus))

        if (completed) {
            val streakState = getOrCreateStreakState()
            dailyQuestDao.upsertStreakState(
                streakState.copy(
                    currentStreak = streakState.currentStreak + 1,
                    lastCompletedDate = today,
                    recoveryPendingFromDate = null
                )
            )
        }
    }

    private suspend fun processMiss(
        streakState: StreakStateEntity,
        wasRecoveryQuest: Boolean,
        missDate: LocalDate
    ): StreakStateEntity {
        val newState = if (wasRecoveryQuest) {
            StreakStateEntity(
                id = 0, currentStreak = 0,
                lastCompletedDate = streakState.lastCompletedDate,
                recoveryPendingFromDate = null,
                streakLostOnDate = missDate.toString()
            )
        } else {
            if (streakState.recoveryPendingFromDate != null) {
                StreakStateEntity(
                    id = 0, currentStreak = 0,
                    lastCompletedDate = streakState.lastCompletedDate,
                    recoveryPendingFromDate = null,
                    streakLostOnDate = missDate.toString()
                )
            } else {
                streakState.copy(
                    recoveryPendingFromDate = missDate.toString(),
                    streakLostOnDate = null
                )
            }
        }
        dailyQuestDao.upsertStreakState(newState)
        return newState
    }

    private suspend fun generateAndSaveQuest(date: LocalDate, isRecovery: Boolean) {
        val quest = if (isRecovery) {
            DailyQuestEntity(
                date = date.toString(),
                type = DailyQuestType.COMPLETE_N_LEVELS.name,
                targetCount = QuestConfig.RECOVERY_TARGET,
                targetLevelId = null,
                progressCount = 0,
                status = QuestStatus.NOT_STARTED.name,
                isRecoveryQuest = true
            )
        } else {
            generateRandomQuest(date)
        }
        dailyQuestDao.upsert(quest)
    }

    private suspend fun generateRandomQuest(date: LocalDate): DailyQuestEntity {
        val roll = Random.nextInt(100)
        return when {
            roll < QuestConfig.TYPE_A_WEIGHT -> {
                DailyQuestEntity(
                    date = date.toString(),
                    type = DailyQuestType.COMPLETE_N_LEVELS.name,
                    targetCount = QuestConfig.TYPE_A_TARGET,
                    targetLevelId = null,
                    progressCount = 0,
                    status = QuestStatus.NOT_STARTED.name,
                    isRecoveryQuest = false
                )
            }
            roll < QuestConfig.TYPE_A_WEIGHT + QuestConfig.TYPE_B_WEIGHT -> {
                val unlockedLevels = levelProgressDao.getUnlockedLevelNumbers()
                if (unlockedLevels.isEmpty()) {
                    DailyQuestEntity(
                        date = date.toString(),
                        type = DailyQuestType.COMPLETE_N_LEVELS.name,
                        targetCount = QuestConfig.TYPE_A_TARGET,
                        targetLevelId = null,
                        progressCount = 0,
                        status = QuestStatus.NOT_STARTED.name,
                        isRecoveryQuest = false
                    )
                } else {
                    val targetLevel = unlockedLevels.random()
                    DailyQuestEntity(
                        date = date.toString(),
                        type = DailyQuestType.COMPLETE_SPECIFIC_LEVEL.name,
                        targetCount = 1,
                        targetLevelId = targetLevel,
                        progressCount = 0,
                        status = QuestStatus.NOT_STARTED.name,
                        isRecoveryQuest = false
                    )
                }
            }
            else -> {
                DailyQuestEntity(
                    date = date.toString(),
                    type = DailyQuestType.COMPLETE_RANDOM_RUN.name,
                    targetCount = 1,
                    targetLevelId = null,
                    progressCount = 0,
                    status = QuestStatus.NOT_STARTED.name,
                    isRecoveryQuest = false
                )
            }
        }
    }

    private fun buildQuestDescription(quest: DailyQuestEntity): String {
        if (quest.isRecoveryQuest) {
            return "Complete ${quest.targetCount} levels to keep your streak"
        }
        return when (quest.type) {
            DailyQuestType.COMPLETE_N_LEVELS.name ->
                "Complete ${quest.targetCount} levels today"
            DailyQuestType.COMPLETE_SPECIFIC_LEVEL.name -> {
                val levelId = quest.targetLevelId
                if (levelId != null) {
                    val level = questionRepository.getLevel(levelId)
                    "Complete Level $levelId: ${level.name} today"
                } else {
                    "Complete a level today"
                }
            }
            DailyQuestType.COMPLETE_RANDOM_RUN.name ->
                "Complete ${quest.targetCount} Random run today"
            else -> "Complete today's quest"
        }
    }

    private suspend fun getOrCreateStreakState(): StreakStateEntity {
        return dailyQuestDao.getStreakState() ?: StreakStateEntity(
            id = 0, currentStreak = 0,
            lastCompletedDate = null, recoveryPendingFromDate = null
        ).also { dailyQuestDao.upsertStreakState(it) }
    }

    private suspend fun initializeStreak() {
        if (dailyQuestDao.getStreakState() == null) {
            dailyQuestDao.upsertStreakState(
                StreakStateEntity(
                    id = 0, currentStreak = 0,
                    lastCompletedDate = null, recoveryPendingFromDate = null
                )
            )
        }
    }

    private fun observeCurrentDate(): Flow<String> = flow {
        var lastEmittedDate: String? = null
        while (true) {
            val today = clock.today().toString()
            if (today != lastEmittedDate) {
                emit(today)
                lastEmittedDate = today
            }
            delay(DATE_POLL_INTERVAL_MS)
        }
    }.distinctUntilChanged()

    companion object {
        private const val DATE_POLL_INTERVAL_MS = 60_000L
    }
}
