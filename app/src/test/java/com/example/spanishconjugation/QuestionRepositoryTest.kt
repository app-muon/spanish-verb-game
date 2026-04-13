package com.example.spanishconjugation

import com.example.spanishconjugation.data.QuestionRepository
import com.example.spanishconjugation.data.model.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuestionRepositoryTest {

    @Test
    fun getLevelOrNull_returnsNullWhenLevelIsMissing() {
        val repository = object : QuestionRepository() {
            override fun getLevels(): List<Level> = emptyList()
        }

        assertNull(repository.getLevelOrNull(999))
    }

    @Test
    fun getLevelOrNull_keepsSpecialLevelsAvailable() {
        val repository = object : QuestionRepository() {
            override fun getLevels(): List<Level> = emptyList()
        }

        assertEquals("Random", repository.getLevelOrNull(QuestionRepository.RANDOM_LEVEL)?.name)
        assertEquals("Random level", repository.getLevelOrNull(QuestionRepository.RANDOM_STANDARD_LEVEL)?.name)
    }
}
