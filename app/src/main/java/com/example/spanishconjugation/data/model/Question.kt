package com.example.spanishconjugation.data.model

data class Question(
    val id: String,
    val level: Int = 0,
    val infinitive: String,
    val template: String,
    val answer: String,
    val sentenceEs: String,
    val sentenceEn: String,
    val person: String,
    val number: String
)

data class Level(
    val level: Int,
    val name: String,
    val tense: String,
    val grammarNote: String,
    val questions: List<Question>
)

data class QuestionsData(
    val levels: List<Level>
)
