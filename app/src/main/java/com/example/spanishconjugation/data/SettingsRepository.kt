package com.example.spanishconjugation.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    fun isDailyQuestEnabled(): Boolean =
        prefs.getBoolean(KEY_DAILY_QUEST_ENABLED, true)

    fun setDailyQuestEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY_QUEST_ENABLED, enabled).apply()
    }

    fun observeDailyQuestEnabled(): Flow<Boolean> = callbackFlow {
        trySend(isDailyQuestEnabled())
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_DAILY_QUEST_ENABLED) {
                trySend(isDailyQuestEnabled())
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    companion object {
        private const val KEY_DAILY_QUEST_ENABLED = "daily_quest_enabled"
    }
}
