package com.example.macro.service

internal object QuizApiClient {
    val dictionaryAvailable = false

    fun dictionaryMeanings(quiz: QuizScreenParser.Quiz): List<String> {
        throw IllegalStateException("Dictionary relay is available only in the debug emulator build")
    }

    fun answer(quiz: QuizScreenParser.Quiz): QuizScreenParser.Choice? {
        throw IllegalStateException("AI relay is available only in the debug emulator build")
    }
}
