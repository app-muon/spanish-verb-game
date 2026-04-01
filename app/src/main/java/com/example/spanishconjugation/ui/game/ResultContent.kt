package com.example.spanishconjugation.ui.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.spanishconjugation.ui.theme.ActionTeal
import com.example.spanishconjugation.ui.theme.CorrectGreen
import com.example.spanishconjugation.ui.theme.PromptBorder
import com.example.spanishconjugation.ui.theme.PromptPanel
import com.example.spanishconjugation.ui.theme.TranslationPanel
import com.example.spanishconjugation.ui.theme.WrongRed
import com.example.spanishconjugation.util.TtsManager
import com.example.spanishconjugation.viewmodel.GameUiState

private const val RESULT_TEMPLATE_BLANK = "_______"
private val ResultInlineSentenceLineHeight = 40.sp
private const val ResultInlineAnswerVerticalOffsetPx = -2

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

private data class DiffWindow(
    val start: Int,
    val valueEndExclusive: Int
)

private fun findDiffWindow(value: String, reference: String): DiffWindow? {
    if (value == reference) return null

    val minLength = minOf(value.length, reference.length)
    var prefixLength = 0
    while (prefixLength < minLength && value[prefixLength] == reference[prefixLength]) {
        prefixLength++
    }

    var valueSuffixIndex = value.lastIndex
    var referenceSuffixIndex = reference.lastIndex
    while (
        valueSuffixIndex >= prefixLength &&
        referenceSuffixIndex >= prefixLength &&
        value[valueSuffixIndex] == reference[referenceSuffixIndex]
    ) {
        valueSuffixIndex--
        referenceSuffixIndex--
    }

    return DiffWindow(
        start = prefixLength,
        valueEndExclusive = valueSuffixIndex + 1
    )
}

internal fun buildDiffAnnotatedAnswer(
    value: String,
    reference: String,
    highlightColor: androidx.compose.ui.graphics.Color
): AnnotatedString {
    val diffWindow = findDiffWindow(value, reference)
    return buildAnnotatedString {
        if (diffWindow == null) {
            append(value)
            return@buildAnnotatedString
        }

        append(value.substring(0, diffWindow.start))
        withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold)) {
            append(value.substring(diffWindow.start, diffWindow.valueEndExclusive))
        }
        append(value.substring(diffWindow.valueEndExclusive))
    }
}

@Composable
fun ResultContent(
    state: GameUiState.ShowingResult,
    ttsManager: TtsManager?,
    onNext: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ttsReady by (ttsManager?.isReady ?: kotlinx.coroutines.flow.MutableStateFlow(false)).collectAsState()
    var showExitDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.sentenceEs, ttsReady) {
        if (ttsReady) {
            ttsManager?.speak(state.sentenceEs)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (showExitDialog) {
            ExitConfirmationDialog(
                onConfirm = {
                    showExitDialog = false
                    onExit()
                },
                onDismiss = { showExitDialog = false }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            OutlinedIconButton(
                onClick = { showExitDialog = true },
                modifier = Modifier.semantics {
                    contentDescription = "Return to home screen"
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = null
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PromptPanel),
            border = BorderStroke(1.dp, PromptBorder),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text(
                    text = state.tense,
                    style = MaterialTheme.typography.labelLarge,
                    color = PromptBorder,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = state.infinitive,
                    style = MaterialTheme.typography.headlineSmall,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = state.subjectPrompt,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = ActionTeal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                val (templatePrefix, templateSuffix) = remember(state.template) {
                    splitResultTemplateAroundBlank(state.template)
                }
                val inlineAnswerId = "resultInlineAnswer"
                val sentenceWithInlineAnswer = remember(templatePrefix, templateSuffix) {
                    buildAnnotatedString {
                        if (templatePrefix.isNotEmpty()) {
                            append(templatePrefix)
                            append(" ")
                        }
                        appendInlineContent(inlineAnswerId, RESULT_TEMPLATE_BLANK)
                        if (templateSuffix.isNotEmpty()) {
                            append(" ")
                            append(templateSuffix)
                        }
                    }
                }
                val inlineAnswerContent = mapOf(
                    inlineAnswerId to InlineTextContent(
                        placeholder = Placeholder(
                            width = 8.5f.em,
                            height = 2.2f.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextTop
                        )
                    ) {
                        Box(
                            modifier = Modifier.offset {
                                IntOffset(0, ResultInlineAnswerVerticalOffsetPx)
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(2.dp, PromptBorder, RoundedCornerShape(10.dp))
                                    .background(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = buildDiffAnnotatedAnswer(
                                        state.answer,
                                        "",
                                        CorrectGreen
                                    ),
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                )

                Text(
                    text = sentenceWithInlineAnswer,
                    inlineContent = inlineAnswerContent,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        lineHeight = ResultInlineSentenceLineHeight
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TranslationPanel),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = state.sentenceEn,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        }

        if (state.incorrectAttempts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (state.incorrectAttempts.size == 1) "Incorrect Answer" else "Incorrect Answers",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    state.incorrectAttempts.forEachIndexed { index, attempt ->
                        IncorrectAttemptBlock(
                            label = "Attempt ${index + 1}",
                            attempt = attempt,
                            correctAnswer = state.answer
                        )
                        if (index < state.incorrectAttempts.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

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
                .semantics { contentDescription = "Next question" },
            colors = ButtonDefaults.buttonColors(containerColor = ActionTeal)
        ) {
            Text("Next")
        }
    }
}

@Composable
private fun IncorrectAttemptBlock(
    label: String,
    attempt: String,
    correctAnswer: String
) {
    val answerStyle = MaterialTheme.typography.bodyLarge

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LabeledAnnotatedLine(
            label = "You wrote:",
            value = buildDiffAnnotatedAnswer(attempt, correctAnswer, WrongRed),
            textStyle = answerStyle
        )
        LabeledAnnotatedLine(
            label = "Correct:",
            value = buildDiffAnnotatedAnswer(correctAnswer, attempt, CorrectGreen),
            textStyle = answerStyle
        )
    }
}

@Composable
private fun LabeledAnnotatedLine(
    label: String,
    value: AnnotatedString,
    textStyle: TextStyle
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = textStyle,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = value,
            style = textStyle,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun splitResultTemplateAroundBlank(template: String): Pair<String, String> {
    val blankMatch = "_+".toRegex().find(template) ?: return template to ""
    val prefix = template.substring(0, blankMatch.range.first).trimEnd()
    val suffix = template.substring(blankMatch.range.last + 1).trimStart()
    return prefix to suffix
}
