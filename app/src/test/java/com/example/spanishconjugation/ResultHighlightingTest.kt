package com.example.spanishconjugation

import com.example.spanishconjugation.ui.game.findAnswerRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResultHighlightingTest {

    @Test
    fun usesTemplateBlankToFindAnswerInsteadOfFirstSubstringMatch() {
        val sentence = "Eso es la respuesta."
        val template = "Eso _______ la respuesta."
        val answer = "es"

        assertEquals(4 until 6, findAnswerRange(sentence, template, answer))
    }

    @Test
    fun fallsBackToWholeWordMatchWhenTemplateCannotBeMapped() {
        val sentence = "Eso es importante."
        val template = "Template without blank"
        val answer = "es"

        assertEquals(4 until 6, findAnswerRange(sentence, template, answer))
    }

    @Test
    fun returnsNullWhenAnswerDoesNotExist() {
        assertNull(findAnswerRange("Ella habla español.", "Ella _______ español.", "come"))
    }
}
