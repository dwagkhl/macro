package com.example.macro.service

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal object OnlineTranslationClient {
    fun translate(text: String): String {
        require(text.isNotBlank() && text.toByteArray(Charsets.UTF_8).size <= 500) {
            "Translation input must be between 1 and 500 UTF-8 bytes"
        }
        val query = URLEncoder.encode(text, "UTF-8")
        val connection = URL("https://api.mymemory.translated.net/get?q=$query&langpair=en%7Cko")
            .openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 2_000
            connection.readTimeout = 3_000
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Translation API returned HTTP ${connection.responseCode}")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
                val buffer = CharArray(4096)
                val result = StringBuilder()
                while (true) {
                    val count = it.read(buffer)
                    if (count < 0) break
                    result.append(buffer, 0, count)
                    check(result.length <= 65_536) { "Translation response is too large" }
                }
                result.toString()
            }
            val response = JSONObject(body)
            check(response.getInt("responseStatus") == 200) { "Translation API returned an error" }
            val translated = response.getJSONObject("responseData").getString("translatedText").trim()
            check(translated.any { it in '가'..'힣' }) { "Translation API returned no Korean text" }
            return translated
        } finally {
            connection.disconnect()
        }
    }
}
