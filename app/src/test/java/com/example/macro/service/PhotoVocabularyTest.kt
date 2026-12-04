package com.example.macro.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoVocabularyTest {
    @Test
    fun looksUpWordsFromEachPhotographedPage() {
        val samples = mapOf(
            "automatic" to "자동적인", "quantitative" to "양적인", "octopus" to "문어",
            "oxygen" to "산소", "consumer goods" to "소비 상품", "cease" to "멈추다",
            "crisis" to "위기", "thrive" to "성공하다", "depression" to "우울증",
            "canalization" to "운하화", "punish" to "처벌하다", "sort" to "종류",
        )
        samples.forEach { (word, expected) ->
            assertTrue("$word missing $expected", PhotoVocabulary.meanings(word).any { it.contains(expected) })
        }
        assertEquals(listOf("~에 민감한"), PhotoVocabulary.meanings("Sensitive to ~"))
        assertTrue(PhotoVocabulary.meanings("not-a-word").isEmpty())
    }

    @Test
    fun photoMeaningsSupportConflictsAndMeaningChoices() {
        val choices = listOf(
            QuizScreenParser.Choice("증가하다", 0), QuizScreenParser.Choice("계속하다", 1),
            QuizScreenParser.Choice("멈추다", 2), QuizScreenParser.Choice("붙잡다", 3),
        )
        assertEquals(choices[2], QuizScreenParser.findStoredMeaning(PhotoVocabulary.meanings("cease"), choices))
        assertNull(QuizScreenParser.findStoredMeaning(
            PhotoVocabulary.meanings("cease") + "증가하다", choices,
        ))
    }

    @Test
    fun looksUpNewPhotographedPagesAndPreservesPreviousMeanings() {
        val samples = listOf(
            "urban" to "도시의", "exclusion" to "제외", "a minority of" to "소수의",
            "be chosen for" to "선택되다", "myth" to "잘못된 통념", "endurance" to "지속",
            "technical" to "전문적인", "approximate" to "근사치인",
            "characteristic" to "특징적인", "a spread of" to "범위",
            "cognition" to "인지", "bi-directionality" to "양방향성",
            "capability" to "능력", "flourish" to "번영하다",
            "multisensory" to "다중 감각의", "texture" to "질감",
            "principle" to "원리", "recognize" to "인식하다",
            "goods" to "상품", "division" to "부서",
            "illusory" to "착각을 일으키게 하는", "finish line" to "결승선",
            "messy" to "골치 아픈", "inhibit" to "방해하다",
            "matter" to "중요하다",
            "individual" to "개별의", "individual" to "개인",
            "take hold" to "확실히 자리를 잡다",
            "push the boundaries" to "경계를 확장하다",
            "hold that" to "~라고 생각하다",
            "afford" to "~할 여유가 있다",
            "persuade A into" to "설득하다",
        )
        samples.forEach { (word, expected) ->
            assertTrue("$word missing $expected", PhotoVocabulary.meanings(word).any { it.contains(expected) })
        }
        val choices = listOf(
            QuizScreenParser.Choice("상품", 0), QuizScreenParser.Choice("물건", 1),
            QuizScreenParser.Choice("부서", 2), QuizScreenParser.Choice("용도", 3),
        )
        assertEquals(choices[0], QuizScreenParser.findStoredMeaning(PhotoVocabulary.meanings("goods"), choices))
        assertTrue(PhotoVocabulary.phrasesForHint("~로 구성되다").contains("be comprised of ~"))
        assertEquals(PhotoVocabulary.meanings("hold that+완전한 절"), PhotoVocabulary.meanings("hold that"))
    }

    @Test
    fun registersWordBattleVocabularyAndItsBlankPhrases() {
        assertEquals(225, WordBattleVocabulary.size)
        assertEquals(listOf("~라고 생각하다"), PhotoVocabulary.meanings("hold that"))
        assertEquals(listOf("~할 여유가 있다"), PhotoVocabulary.meanings("afford"))

        val choices = listOf("of", "in", "for", "to").mapIndexed { index, text ->
            QuizScreenParser.Choice(text, index)
        }
        val quiz = QuizScreenParser.Quiz(
            QuizScreenParser.Type.BLANK,
            "a minority ___ ~",
            "소수의 ~",
            "1번째 문제",
            choices,
        )
        assertEquals(
            choices[0],
            QuizScreenParser.findBlank(quiz, PhotoVocabulary.phrasesForHint(quiz.hint)),
        )
        val thatChoices = listOf("that", "what", "which", "whether").mapIndexed { index, text ->
            QuizScreenParser.Choice(text, index)
        }
        val thatQuiz = QuizScreenParser.Quiz(
            QuizScreenParser.Type.BLANK,
            "hold ___ +완전한 절",
            "~라고 생각하다",
            "2번째 문제",
            thatChoices,
        )
        assertEquals(
            thatChoices[0],
            QuizScreenParser.findBlank(thatQuiz, PhotoVocabulary.phrasesForHint(thatQuiz.hint)),
        )
    }

    @Test
    fun photoPhrasesSolveBlanksOnlyWhenHintMatches() {
        val choices = listOf("for", "to", "with", "at").mapIndexed { i, text ->
            QuizScreenParser.Choice(text, i)
        }
        val quiz = QuizScreenParser.Quiz(
            QuizScreenParser.Type.BLANK, "sensitive ___ ~", "~에 민감한", "1번째 문제", choices,
        )
        assertEquals(choices[1], QuizScreenParser.findBlank(quiz, PhotoVocabulary.phrasesForHint(quiz.hint)))
        val phraseQuiz = quiz.copy(question = "which is ___ say", hint = "즉, 다시 말해서")
        assertEquals(choices[1], QuizScreenParser.findBlank(
            phraseQuiz, PhotoVocabulary.phrasesForHint(phraseQuiz.hint),
        ))
        assertTrue(PhotoVocabulary.phrasesForHint("잘못된 뜻").isEmpty())
        assertNull(QuizScreenParser.findBlank(quiz.copy(hint = "다른 뜻"), emptyList()))
    }
}
