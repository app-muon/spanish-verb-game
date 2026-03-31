package com.example.spanishconjugation.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.spanishconjugation.data.DailyQuestUiState
import com.example.spanishconjugation.ui.theme.DailyQuestBlue
import com.example.spanishconjugation.ui.theme.DailyQuestBlueLight
import com.example.spanishconjugation.ui.theme.QuestCompletedGreen
import com.example.spanishconjugation.ui.theme.RecoveryAmber
import com.example.spanishconjugation.ui.theme.RecoveryAmberLight
import com.example.spanishconjugation.ui.theme.StreakLostRed

@Composable
fun DailyQuestCard(state: DailyQuestUiState.Active) {
    val borderColor = when {
        state.isCompleted -> QuestCompletedGreen
        state.isAtRisk -> RecoveryAmber
        state.streakJustLost -> StreakLostRed
        else -> Color.Transparent
    }

    val containerColor = when {
        state.isCompleted -> QuestCompletedGreen.copy(alpha = 0.08f)
        state.isAtRisk -> RecoveryAmberLight.copy(alpha = 0.5f)
        state.streakJustLost -> StreakLostRed.copy(alpha = 0.06f)
        else -> DailyQuestBlueLight
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = if (borderColor != Color.Transparent) BorderStroke(2.dp, borderColor) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.isRecoveryQuest && !state.isCompleted) "Recovery Quest"
                        else if (state.isCompleted) "Quest Complete"
                        else "Daily Quest",
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            state.isCompleted -> QuestCompletedGreen
                            state.isAtRisk -> RecoveryAmber
                            state.streakJustLost -> StreakLostRed
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.questDescription,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (state.isCompleted) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "Completed",
                        tint = QuestCompletedGreen,
                        modifier = Modifier.size(28.dp)
                    )
                } else if (state.isAtRisk) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = "Streak at risk",
                        tint = RecoveryAmber,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            if (!state.isCompleted) {
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { state.progressCount.toFloat() / state.targetCount.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    color = when {
                        state.isAtRisk -> RecoveryAmber
                        state.streakJustLost -> StreakLostRed
                        else -> DailyQuestBlue
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${state.progressCount} / ${state.targetCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Streak: ${state.currentStreak} day${if (state.currentStreak != 1) "s" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        state.isAtRisk -> RecoveryAmber
                        state.streakJustLost -> StreakLostRed
                        state.currentStreak > 0 -> MaterialTheme.colorScheme.primary
                        else -> DailyQuestBlue
                    }
                )
                if (state.isAtRisk) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "at risk",
                        style = MaterialTheme.typography.labelSmall,
                        color = RecoveryAmber,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (state.streakJustLost) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your streak was lost. Start a new one today!",
                    style = MaterialTheme.typography.bodySmall,
                    color = StreakLostRed
                )
            }
        }
    }
}
