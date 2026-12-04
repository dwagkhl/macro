package com.example.macro.service

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal object QuizApiClient {
    val dictionaryAvailable = true

    fun dictionaryMeanings(quiz: QuizScreenParser.Quiz): List<String> {
        val result = request(quiz, "dictionary").getJSONArray("meanings")
        if (result.length() > 100) throw IllegalStateException("Too many dictionary results")
        return (0 until result.length()).map { result.getString(it) }
    }

    fun answer(quiz: QuizScreenParser.Quiz): QuizScreenParser.Choice? {
        val value = request(quiz, "answer").get("answer")
        if (value !is Int || value !in 0..4) throw IllegalStateException("Invalid quiz relay answer")
        return if (value == 0) null else quiz.choices[value - 1]
    }

    private fun request(quiz: QuizScreenParser.Quiz, endpoint: String): JSONObject {
        val request = JSONObject()
            .put("type", if (quiz.type == QuizScreenParser.Type.MEANING) "meaning" else "blank")
            .put("question", quiz.question)
            .put("hint", quiz.hint)
            .put("choices", JSONArray(quiz.choices.map { it.text }))
        val connection = URL("http://127.0.0.1:8787/$endpoint").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 1_000
            connection.readTimeout = if (endpoint == "dictionary") 3_000 else 6_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Quiz relay returned HTTP ${connection.responseCode}")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}
