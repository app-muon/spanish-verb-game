package com.example.spanishconjugation.ui.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.spanishconjugation.ui.theme.CorrectGreen
import com.example.spanishconjugation.ui.theme.ActionTeal
import com.example.spanishconjugation.ui.theme.InputBorder
import com.example.spanishconjugation.ui.theme.PartialYellow
import com.example.spanishconjugation.ui.theme.WrongRed
import com.example.spanishconjugation.viewmodel.FeedbackState
import com.example.spanishconjugation.viewmodel.GameUiState

@Composable
fun QuestionContent(
    state: GameUiState.Questioning,
    onInputChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var showExitDialog by remember { mutableStateOf(false) }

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
            shakeOffset.snapTo(0f)
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 550
                    24f at 40
                    -24f at 90
                    20f at 140
                    -20f at 190
                    14f at 250
                    -14f at 310
                    8f at 390
                    -8f at 470
                    0f at 550
                }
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
            FeedbackState.WRONG_FIRST,
            FeedbackState.WRONG_SECOND -> WrongRed.copy(alpha = 0.15f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "feedbackBg"
    )

    val inputBorderColor by animateColorAsState(
        targetValue = when (state.feedback) {
            FeedbackState.WRONG_FIRST,
            FeedbackState.WRONG_SECOND -> WrongRed
            else -> InputBorder
        },
        label = "inputBorderColor"
    )

    val isInputEnabled = state.feedback == FeedbackState.NONE
    val submitCurrentAnswer = {
        if (isInputEnabled && textFieldValue.text.isNotBlank()) {
            onSubmit(textFieldValue.text)
        }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .imePadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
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

        GameRoundHeader(
            questionIndex = state.questionIndex,
            totalQuestions = state.totalQuestions,
            score = state.score,
            onHomeClick = { showExitDialog = true }
        )

        Spacer(modifier = Modifier.height(20.dp))

        GamePromptCard(
            tense = state.tense,
            infinitive = state.infinitive,
            subjectPrompt = state.subjectPrompt,
            template = state.template
        ) {
            Box(
                modifier = Modifier.offset {
                    androidx.compose.ui.unit.IntOffset(shakeOffset.value.toInt(), 0)
                }
            ) {
                EditableInlineAnswerBox(
                    value = textFieldValue,
                    onValueChange = { newValue ->
                        textFieldValue = newValue
                        onInputChange(newValue.text)
                    },
                    enabled = isInputEnabled,
                    borderColor = inputBorderColor,
                    cursorBrush = SolidColor(ActionTeal),
                    focusRequester = focusRequester,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = { submitCurrentAnswer() }
                    ),
                    modifier = Modifier.semantics {
                        contentDescription = "Type your conjugated verb answer"
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val accentChars = listOf("\u00e1", "\u00e9", "\u00ed", "\u00f3", "\u00fa", "\u00f1")
        val accentLabels = listOf("a with accent", "e with accent", "i with accent", "o with accent", "u with accent", "n with tilde")

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                accentChars.forEachIndexed { index, char ->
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

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = submitCurrentAnswer,
            enabled = isInputEnabled && textFieldValue.text.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Submit answer" },
            colors = ButtonDefaults.buttonColors(
                containerColor = ActionTeal
            )
        ) {
            Text("Submit", style = MaterialTheme.typography.titleMedium)
        }
    }
}
