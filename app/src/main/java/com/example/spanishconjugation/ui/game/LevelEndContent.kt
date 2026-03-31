package com.example.spanishconjugation.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.spanishconjugation.config.GameConfig
import com.example.spanishconjugation.ui.theme.CorrectGreen
import com.example.spanishconjugation.ui.theme.WrongRed
import com.example.spanishconjugation.viewmodel.GameUiState
import com.example.spanishconjugation.viewmodel.IncorrectRecord

@Composable
fun LevelEndContent(
    state: GameUiState.LevelEnd,
    onTryAgain: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "${state.score} / ${state.totalQuestions}",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = if (state.passed) CorrectGreen else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (state.passed) {
                Text(
                    text = "Level Complete!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = CorrectGreen,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.levelNum in 1 until GameConfig.MAX_STANDARD_LEVEL) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Next level unlocked!",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Text(
                    text = "Keep practicing!",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "You need ${GameConfig.PASS_THRESHOLD}/${state.totalQuestions} to advance.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                OutlinedButton(
                    onClick = onBackToHome,
                    modifier = Modifier.semantics {
                        contentDescription = "Return to home screen"
                    }
                ) {
                    Text("Home")
                }
                Spacer(modifier = Modifier.width(16.dp))
                Button(
                    onClick = onTryAgain,
                    modifier = Modifier.semantics {
                        contentDescription = "Try this level again"
                    }
                ) {
                    Text(if (state.passed) "Play Again" else "Try Again")
                }
            }
        }

        if (state.incorrectAnswers.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Incorrect Answers",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(state.incorrectAnswers) { record ->
                IncorrectAnswerCard(record)
            }
        }
    }
}

@Composable
private fun IncorrectAnswerCard(record: IncorrectRecord) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = record.template,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "(${record.infinitive})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            record.userAnswers.forEachIndexed { index, userAnswer ->
                Row {
                    Text(
                        text = if (index == 0) "Your answer: " else "Your answer ${index + 1}: ",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = userAnswer,
                        style = MaterialTheme.typography.bodySmall,
                        color = WrongRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (record.userAnswers.isEmpty()) {
                Row {
                    Text(
                        text = "Your answer: ",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "-",
                        style = MaterialTheme.typography.bodySmall,
                        color = WrongRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Row {
                Text(
                    text = "Correct: ",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = record.correctAnswer,
                    style = MaterialTheme.typography.bodySmall,
                    color = CorrectGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
