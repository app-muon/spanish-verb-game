package com.example.spanishconjugation.ui.game

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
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
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.spanishconjugation.ui.theme.CorrectGreen
import com.example.spanishconjugation.ui.theme.ActionTeal
import com.example.spanishconjugation.ui.theme.InputBorder
import com.example.spanishconjugation.ui.theme.InputPanel
import com.example.spanishconjugation.ui.theme.PartialYellow
import com.example.spanishconjugation.ui.theme.PromptBorder
import com.example.spanishconjugation.ui.theme.PromptPanel
import com.example.spanishconjugation.ui.theme.WrongRed
import com.example.spanishconjugation.viewmodel.FeedbackState
import com.example.spanishconjugation.viewmodel.GameUiState

private const val TEMPLATE_BLANK = "_______"
private val InlineSentenceLineHeight = 40.sp
private const val InlineAnswerVerticalOffsetPx = -2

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

    val inputPanelColor by animateColorAsState(
        targetValue = when (state.feedback) {
            FeedbackState.WRONG_FIRST,
            FeedbackState.WRONG_SECOND -> WrongRed.copy(alpha = 0.12f)
            else -> InputPanel
        },
        label = "inputPanelColor"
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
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

            Text(
                text = "Question ${state.questionIndex} / ${state.totalQuestions}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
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
            modifier = Modifier.fillMaxWidth(),
            color = ActionTeal
        )

        Spacer(modifier = Modifier.height(20.dp))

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
                    color = MaterialTheme.colorScheme.onSurface,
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
                    splitTemplateAroundBlank(state.template)
                }
                val inlineAnswerId = "inlineAnswer"
                val sentenceWithInlineAnswer = remember(templatePrefix, templateSuffix) {
                    buildAnnotatedString {
                        if (templatePrefix.isNotEmpty()) {
                            append(templatePrefix)
                            append(" ")
                        }
                        appendInlineContent(inlineAnswerId, TEMPLATE_BLANK)
                        if (templateSuffix.isNotEmpty()) {
                            append(" ")
                            append(templateSuffix)
                        }
                    }
                }
                val inlineAnswerField = mapOf(
                    inlineAnswerId to InlineTextContent(
                        placeholder = Placeholder(
                            width = 8.5f.em,
                            height = 2.2f.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextTop
                        )
                    ) {
                        Box(
                            modifier = Modifier.offset {
                                IntOffset(shakeOffset.value.toInt(), InlineAnswerVerticalOffsetPx)
                            }
                        ) {
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = { newValue ->
                                    textFieldValue = newValue
                                    onInputChange(newValue.text)
                                },
                                enabled = isInputEnabled,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.headlineSmall.copy(
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitCurrentAnswer() }
                                ),
                                cursorBrush = SolidColor(ActionTeal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                                    .semantics { contentDescription = "Type your conjugated verb answer" },
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(2.dp, inputBorderColor, RoundedCornerShape(10.dp))
                                            .background(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        innerTextField()
                                    }
                                }
                            )
                        }
                    }
                )

                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = sentenceWithInlineAnswer,
                    inlineContent = inlineAnswerField,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        lineHeight = InlineSentenceLineHeight
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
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

private fun splitTemplateAroundBlank(template: String): Pair<String, String> {
    val blankIndex = template.indexOf(TEMPLATE_BLANK)
    if (blankIndex < 0) return template to ""
    val prefix = template.substring(0, blankIndex).trimEnd()
    val suffix = template.substring(blankIndex + TEMPLATE_BLANK.length).trimStart()
    return prefix to suffix
}
