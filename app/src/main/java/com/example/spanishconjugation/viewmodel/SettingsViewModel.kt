package com.example.spanishconjugation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spanishconjugation.data.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class SettingsViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val isDailyQuestEnabled: StateFlow<Boolean> = settingsRepository.observeDailyQuestEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun toggleDailyQuest(enabled: Boolean) {
        settingsRepository.setDailyQuestEnabled(enabled)
    }
}
