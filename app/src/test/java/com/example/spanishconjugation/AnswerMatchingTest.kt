package com.example.spanishconjugation

import org.junit.Assert.*
import org.junit.Test

/**
 * Tests for the answer matching logic used in GameViewModel.submitAnswer().
 * The rule: input.trim().equals(answer, ignoreCase = true)
 * Accents are significant — they must NOT be stripped.
 */
class AnswerMatchingTest {

    private fun matches(userInput: String, answer: String): Boolean {
        return userInput.trim().equals(answer, ignoreCase = true)
    }

    @Test
    fun exactMatch() {
        assertTrue(matches("habla", "habla"))
    }

    @Test
    fun caseInsensitive() {
        assertTrue(matches("Habla", "habla"))
        assertTrue(matches("HABLA", "habla"))
        assertTrue(matches("habla", "Habla"))
    }

    @Test
    fun trailingWhitespace() {
        assertTrue(matches("habla ", "habla"))
        assertTrue(matches(" habla", "habla"))
        assertTrue(matches("  habla  ", "habla"))
    }

    @Test
    fun accentRequired() {
        // "esta" (this) != "está" (is) — accents change meaning
        assertFalse(matches("esta", "está"))
        assertFalse(matches("Esta", "está"))
    }

    @Test
    fun accentCorrect() {
        assertTrue(matches("está", "está"))
        assertTrue(matches("Está", "está"))
        assertTrue(matches(" está ", "está"))
    }

    @Test
    fun accentOnDifferentVowel() {
        assertFalse(matches("empezais", "empezáis"))
        assertTrue(matches("empezáis", "empezáis"))
    }

    @Test
    fun emptyInput() {
        assertFalse(matches("", "habla"))
        assertFalse(matches("   ", "habla"))
    }

    @Test
    fun wrongAnswer() {
        assertFalse(matches("hablo", "habla"))
        assertFalse(matches("hablas", "habla"))
    }

    @Test
    fun enyeRequired() {
        assertFalse(matches("ano", "año"))
        assertTrue(matches("año", "año"))
        assertTrue(matches("Año", "año"))
    }
}
