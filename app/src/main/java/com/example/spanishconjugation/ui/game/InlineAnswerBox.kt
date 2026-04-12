package com.example.spanishconjugation.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val InlineAnswerBoxWidth: Dp = 176.dp
internal val InlineSentenceLineHeight = 36.sp
internal const val InlineAnswerVerticalOffsetPx = -2

@Composable
internal fun promptTextStyle(
    color: Color = MaterialTheme.colorScheme.onSurface
): TextStyle = MaterialTheme.typography.titleLarge.copy(color = color)

@Composable
internal fun ReadOnlyInlineAnswerBox(
    value: String,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    EditableInlineAnswerBox(
        value = TextFieldValue(value),
        onValueChange = {},
        enabled = true,
        readOnly = true,
        borderColor = borderColor,
        textColor = borderColor,
        cursorBrush = SolidColor(Color.Transparent),
        focusRequester = null,
        modifier = modifier
    )
}

@Composable
internal fun EditableInlineAnswerBox(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    enabled: Boolean,
    readOnly: Boolean = false,
    borderColor: Color,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    cursorBrush: Brush,
    focusRequester: FocusRequester?,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions(),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.offset {
            IntOffset(0, InlineAnswerVerticalOffsetPx)
        }
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = readOnly,
            singleLine = true,
            textStyle = promptTextStyle(
                color = textColor
            ).copy(
                textAlign = TextAlign.Center,
            ),
            cursorBrush = cursorBrush,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier
                .width(InlineAnswerBoxWidth)
                .then(
                    if (focusRequester != null) {
                        Modifier.focusRequester(focusRequester)
                    } else {
                        Modifier
                    }
                ),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(2.dp, borderColor, RoundedCornerShape(10.dp))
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
