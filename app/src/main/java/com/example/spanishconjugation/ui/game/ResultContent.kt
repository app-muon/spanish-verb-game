package com.example.spanishconjugation.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.spanishconjugation.ui.theme.CorrectGreen
import com.example.spanishconjugation.util.TtsManager
import com.example.spanishconjugation.viewmodel.GameUiState

@Composable
fun ResultContent(
    state: GameUiState.ShowingResult,
    ttsManager: TtsManager?,
    onNext: () -> Unit,
    onAutoAdvanceStart: () -> Unit
) {
    val ttsReady by (ttsManager?.isReady ?: kotlinx.coroutines.flow.MutableStateFlow(false)).collectAsState()

    LaunchedEffect(state.sentenceEs, ttsReady) {
        if (ttsReady) {
            ttsManager?.speak(state.sentenceEs)
        }
    }

    LaunchedEffect(state.sentenceEs) {
        onAutoAdvanceStart()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val annotated = buildAnnotatedString {
            val sentence = state.sentenceEs
            val answer = state.answer
            val idx = sentence.indexOf(answer, ignoreCase = true)
            if (idx >= 0) {
                append(sentence.substring(0, idx))
                withStyle(SpanStyle(color = CorrectGreen, fontWeight = FontWeight.Bold)) {
                    append(sentence.substring(idx, idx + answer.length))
                }
                append(sentence.substring(idx + answer.length))
            } else {
                append(sentence)
            }
        }

        Text(
            text = annotated,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = state.sentenceEn,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (ttsReady) {
                IconButton(
                    onClick = { ttsManager?.speak(state.sentenceEs) },
                    modifier = Modifier.semantics {
                        contentDescription = "Replay pronunciation"
                    }
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Replay",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Next question" }
        ) {
            Text("Next")
        }
    }
}
