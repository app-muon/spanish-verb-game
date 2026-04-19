package com.example.spanishconjugation.ui.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    questionId: String,
    infinitive: String,
    subjectPrompt: String,
    template: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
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
                top = 10.dp,
                end = 20.dp,
                bottom = 6.dp
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = tense,
                    style = MaterialTheme.typography.labelLarge,
                    color = PromptBorder,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = questionId,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = PromptBorder.copy(alpha = 0.7f),
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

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

            val promptSegments = remember(template) {
                buildPromptSegments(template)
            }

            TemplateSentence(
                segments = promptSegments,
                answerContent = answerContent,
                trailingContent = trailingContent
            )
        }
    }
}

private sealed interface PromptSegment {
    data class Text(val value: String) : PromptSegment
    data object Answer : PromptSegment
}

private fun buildPromptSegments(template: String): List<PromptSegment> {
    val (templatePrefix, templateSuffix) = splitTemplateAroundBlank(template)
    val segments = mutableListOf<PromptSegment>()
    segments += tokenizeTemplatePart(
        text = templatePrefix,
        appendTrailingSpaceToLastToken = templatePrefix.isNotBlank()
    ).map(PromptSegment::Text)
    segments += PromptSegment.Answer
    segments += tokenizeTemplatePart(
        text = templateSuffix,
        prependLeadingSpaceToFirstToken = templateSuffix.isNotBlank()
    ).map(PromptSegment::Text)
    return segments
}

private fun tokenizeTemplatePart(
    text: String,
    prependLeadingSpaceToFirstToken: Boolean = false,
    appendTrailingSpaceToLastToken: Boolean = false
): List<String> {
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return words.mapIndexed { index, word ->
        buildString {
            if (index == 0 && prependLeadingSpaceToFirstToken) append(" ")
            append(word)
            val isLast = index == words.lastIndex
            if (!isLast || appendTrailingSpaceToLastToken) append(" ")
        }
    }
}

@Composable
private fun TemplateSentence(
    segments: List<PromptSegment>,
    answerContent: @Composable () -> Unit,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            segments.forEach { segment ->
                when (segment) {
                    is PromptSegment.Text -> Text(
                        text = segment.value,
                        style = promptTextStyle().copy(lineHeight = InlineSentenceLineHeight),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    PromptSegment.Answer -> Box {
                        answerContent()
                    }
                }
            }
            if (trailingContent != null) {
                Box {
                    trailingContent()
                }
            }
        }
    ) { measurables, constraints ->
        if (measurables.isEmpty()) {
            return@Layout layout(constraints.minWidth, 0) {}
        }

        val placeables = measurables.map { measurable ->
            measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        }

        data class Line(val items: MutableList<Pair<Int, androidx.compose.ui.layout.Placeable>>, var width: Int, var height: Int)

        val maxWidth = constraints.maxWidth
        val lines = mutableListOf<Line>()
        var currentLine = Line(mutableListOf(), 0, 0)

        placeables.forEachIndexed { index, placeable ->
            val proposedWidth = currentLine.width + placeable.width
            if (currentLine.items.isNotEmpty() && proposedWidth > maxWidth) {
                lines += currentLine
                currentLine = Line(mutableListOf(), 0, 0)
            }
            currentLine.items += index to placeable
            currentLine.width += placeable.width
            currentLine.height = maxOf(currentLine.height, placeable.height)
        }
        if (currentLine.items.isNotEmpty()) {
            lines += currentLine
        }

        val totalHeight = lines.sumOf { it.height }
        val layoutWidth = maxOf(constraints.minWidth, minOf(maxWidth, constraints.maxWidth))
        val layoutHeight = maxOf(constraints.minHeight, minOf(totalHeight, constraints.maxHeight))

        layout(layoutWidth, layoutHeight) {
            var y = 0
            lines.forEach { line ->
                var x = ((layoutWidth - line.width) / 2).coerceAtLeast(0)
                line.items.forEach { (_, placeable) ->
                    val yOffset = (line.height - placeable.height) / 2
                    placeable.placeRelative(x, y + yOffset)
                    x += placeable.width
                }
                y += line.height
            }
        }
    }
}
