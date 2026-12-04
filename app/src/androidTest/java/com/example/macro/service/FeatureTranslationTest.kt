package com.example.macro.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class FeatureTranslationTest {
    @Test
    fun featureMatchesQuizChoiceWithDeviceModels() {
        fun translator(source: String, target: String) = Translation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build(),
        )
        val forward = translator(TranslateLanguage.ENGLISH, TranslateLanguage.KOREAN)
        val reverse = translator(TranslateLanguage.KOREAN, TranslateLanguage.ENGLISH)
        try {
            val conditions = DownloadConditions.Builder().build()
            Tasks.await(forward.downloadModelIfNeeded(conditions), 90, TimeUnit.SECONDS)
            Tasks.await(reverse.downloadModelIfNeeded(conditions), 90, TimeUnit.SECONDS)
            val choices = listOf("결함", "실패", "생물", "특성").mapIndexed { index, text ->
                QuizScreenParser.Choice(text, index)
            }
            val meaning = Tasks.await(forward.translate("feature"), 30, TimeUnit.SECONDS)
            val result = QuizScreenParser.findMeaning(meaning, choices) ?: run {
                val translations = choices.map { choice ->
                    choice to Tasks.await(reverse.translate(choice.text), 30, TimeUnit.SECONDS)
                }
                QuizScreenParser.findReverseMeaning("feature", translations)
            }
            assertEquals("Forward translation: $meaning", choices[3], result)
        } finally {
            forward.close()
            reverse.close()
        }
    }
}
