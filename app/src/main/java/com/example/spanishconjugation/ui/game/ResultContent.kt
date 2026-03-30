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
import androidx.compose.ui.text.AnnotatedString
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

internal fun findAnswerRange(sentence: String, template: String, answer: String): IntRange? {
    val blankMatch = "_+".toRegex().find(template)
    if (blankMatch != null) {
        val prefix = template.substring(0, blankMatch.range.first)
        val suffix = template.substring(blankMatch.range.last + 1)

        val start = when {
            prefix.isEmpty() -> 0
            else -> sentence.indexOf(prefix, ignoreCase = true)
                .takeIf { it >= 0 }
                ?.let { it + prefix.length }
        }

        if (start != null) {
            val endExclusive = when {
                suffix.isEmpty() -> start + answer.length
                else -> sentence.indexOf(suffix, startIndex = start, ignoreCase = true)
                    .takeIf { it >= 0 }
            }

            if (endExclusive != null && endExclusive > start) {
                return start until endExclusive
            }
        }
    }

    var searchStart = 0
    while (searchStart < sentence.length) {
        val idx = sentence.indexOf(answer, startIndex = searchStart, ignoreCase = true)
        if (idx < 0) break

        val beforeIsLetter = idx > 0 && sentence[idx - 1].isLetter()
        val afterIndex = idx + answer.length
        val afterIsLetter = afterIndex < sentence.length && sentence[afterIndex].isLetter()
        if (!beforeIsLetter && !afterIsLetter) {
            return idx until afterIndex
        }
        searchStart = idx + 1
    }

    val fallbackIndex = sentence.indexOf(answer, ignoreCase = true)
    return if (fallbackIndex >= 0) fallbackIndex until (fallbackIndex + answer.length) else null
}

internal fun buildHighlightedSentence(sentence: String, template: String, answer: String): AnnotatedString {
    val highlightRange = findAnswerRange(sentence, template, answer)
    return buildAnnotatedString {
        if (highlightRange == null) {
            append(sentence)
            return@buildAnnotatedString
        }

        append(sentence.substring(0, highlightRange.first))
        withStyle(SpanStyle(color = CorrectGreen, fontWeight = FontWeight.Bold)) {
            append(sentence.substring(highlightRange))
        }
        append(sentence.substring(highlightRange.last + 1))
    }
}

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
        val annotated = buildHighlightedSentence(
            sentence = state.sentenceEs,
            template = state.template,
            answer = state.answer
        )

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
