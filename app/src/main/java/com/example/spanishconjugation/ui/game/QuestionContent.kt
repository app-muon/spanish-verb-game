package com.example.spanishconjugation.ui.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.spanishconjugation.ui.theme.CorrectGreen
import com.example.spanishconjugation.ui.theme.PartialYellow
import com.example.spanishconjugation.ui.theme.WrongRed
import com.example.spanishconjugation.viewmodel.FeedbackState
import com.example.spanishconjugation.viewmodel.GameUiState

@Composable
fun QuestionContent(
    state: GameUiState.Questioning,
    onInputChange: (String) -> Unit,
    onSubmit: (String) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val shakeOffset = remember { Animatable(0f) }

    // Maintain TextFieldValue locally to preserve cursor position
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = state.userInput, selection = TextRange(state.userInput.length)))
    }

    // Sync from ViewModel when the text changes externally (e.g., cleared on wrong attempt)
    LaunchedEffect(state.userInput) {
        if (textFieldValue.text != state.userInput) {
            textFieldValue = TextFieldValue(
                text = state.userInput,
                selection = TextRange(state.userInput.length)
            )
        }
    }

    LaunchedEffect(state.feedback) {
        if (state.feedback == FeedbackState.WRONG_FIRST) {
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.3f, stiffness = 2000f),
                initialVelocity = 800f
            )
        }
    }

    LaunchedEffect(state.questionIndex, state.attemptNumber) {
        if (state.feedback == FeedbackState.NONE) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val backgroundColor by animateColorAsState(
        targetValue = when (state.feedback) {
            FeedbackState.CORRECT_FIRST -> CorrectGreen.copy(alpha = 0.15f)
            FeedbackState.CORRECT_SECOND -> PartialYellow.copy(alpha = 0.15f)
            FeedbackState.WRONG_SECOND -> WrongRed.copy(alpha = 0.15f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "feedbackBg"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Question ${state.questionIndex} / ${state.totalQuestions}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Score: ${state.score}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { state.questionIndex.toFloat() / state.totalQuestions },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = state.template,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "(${state.infinitive})",
            style = MaterialTheme.typography.titleMedium,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = state.subjectPrompt,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (state.attemptNumber == 2 && state.feedback == FeedbackState.NONE) {
            Text(
                text = "Try again! (Attempt 2 of 2)",
                style = MaterialTheme.typography.bodyMedium,
                color = WrongRed
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        val isInputEnabled = state.feedback == FeedbackState.NONE ||
                state.feedback == FeedbackState.WRONG_FIRST

        OutlinedTextField(
            value = textFieldValue,
            onValueChange = { newValue ->
                textFieldValue = newValue
                onInputChange(newValue.text)
            },
            enabled = isInputEnabled,
            label = { Text("Your answer") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .offset { IntOffset(shakeOffset.value.toInt(), 0) }
                .semantics { contentDescription = "Type your conjugated verb answer" }
        )

        Spacer(modifier = Modifier.height(8.dp))

        val accentChars = listOf("\u00e1", "\u00e9", "\u00ed", "\u00f3", "\u00fa", "\u00f1")
        val accentLabels = listOf("a with accent", "e with accent", "i with accent", "o with accent", "u with accent", "n with tilde")

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            accentChars.chunked(3).forEachIndexed { rowIndex, chars ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chars.forEachIndexed { columnIndex, char ->
                        val index = rowIndex * 3 + columnIndex
                        OutlinedButton(
                            onClick = {
                                val cursorPos = textFieldValue.selection.start
                                val before = textFieldValue.text.substring(0, cursorPos)
                                val after = textFieldValue.text.substring(cursorPos)
                                val newText = before + char + after
                                val newCursor = cursorPos + char.length
                                textFieldValue = TextFieldValue(
                                    text = newText,
                                    selection = TextRange(newCursor)
                                )
                                onInputChange(newText)
                            },
                            enabled = isInputEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .semantics {
                                    contentDescription = "Insert ${accentLabels[index]}"
                                }
                        ) {
                            Text(char, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { onSubmit(textFieldValue.text) },
            enabled = isInputEnabled && textFieldValue.text.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Submit answer" },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("Submit", style = MaterialTheme.typography.titleMedium)
        }
    }
}
