package com.example.spanishconjugation.ui.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.example.spanishconjugation.ui.theme.ActionTeal
import com.example.spanishconjugation.ui.theme.PromptBorder
import com.example.spanishconjugation.ui.theme.PromptPanel

@Composable
internal fun GameRoundHeader(
    questionIndex: Int,
    totalQuestions: Int,
    score: Int,
    onHomeClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedIconButton(
            onClick = onHomeClick,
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
            text = "Question $questionIndex / $totalQuestions",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )

        Text(
            text = "Score: $score",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    LinearProgressIndicator(
        progress = { questionIndex.toFloat() / totalQuestions },
        modifier = Modifier.fillMaxWidth(),
        color = ActionTeal
    )
}

@Composable
internal fun GamePromptCard(
    tense: String,
    infinitive: String,
    subjectPrompt: String,
    template: String,
    modifier: Modifier = Modifier,
    answerContent: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PromptPanel),
        border = BorderStroke(1.dp, PromptBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(
                start = 20.dp,
                top = 18.dp,
                end = 20.dp,
                bottom = 8.dp
            )
        ) {
            Text(
                text = tense,
                style = MaterialTheme.typography.labelLarge,
                color = PromptBorder,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = infinitive,
                style = promptTextStyle(),
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = subjectPrompt,
                style = promptTextStyle(color = ActionTeal),
                fontWeight = FontWeight.Medium,
                color = ActionTeal,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            val sentenceWithInlineAnswer = remember(template) {
                buildInlineTemplateSentence(template)
            }

            TemplateSentence(
                sentence = sentenceWithInlineAnswer,
                answerContent = answerContent
            )
        }
    }
}

@Composable
private fun TemplateSentence(
    sentence: AnnotatedString,
    answerContent: @Composable () -> Unit
) {
    Text(
        modifier = Modifier.fillMaxWidth(),
        text = sentence,
        inlineContent = mapOf(
            InlineTemplateAnswerIdKey to InlineTextContent(
                placeholder = Placeholder(
                    width = InlineAnswerPlaceholderWidth.em,
                    height = InlineAnswerPlaceholderHeight.em,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextTop
                )
            ) {
                answerContent()
            }
        ),
        style = promptTextStyle().copy(
            lineHeight = InlineSentenceLineHeight
        ),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center
    )
}

private const val InlineTemplateAnswerIdKey = "inlineAnswerSlot"

internal fun buildInlineTemplateSentence(
    template: String
): AnnotatedString {
    val (templatePrefix, templateSuffix) = splitTemplateAroundBlank(template)
    return androidx.compose.ui.text.buildAnnotatedString {
        if (templatePrefix.isNotEmpty()) {
            append(templatePrefix)
            append(" ")
        }
        appendInlineContent(InlineTemplateAnswerIdKey, InlineTemplateBlankFallback)
        if (templateSuffix.isNotEmpty()) {
            append(" ")
            append(templateSuffix)
        }
    }
}
