package com.example.macro.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizScreenParserTest {
    private fun entry(text: String, button: Boolean = false) = QuizScreenParser.Entry(text, button)

    @Test
    fun meaningQuestionMatchesFourthChoice() {
        val quiz = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 1번째 문제 · 정답 0개"), entry("distortion"),
            entry("알맞은 뜻을 고르세요"),
            entry("1 분배", true), entry("2 주의 산만", true),
            entry("3 구별", true), entry("4 왜곡", true),
        )))
        assertEquals(6, QuizScreenParser.findMeaning("왜곡", quiz.choices)?.entryIndex)
        assertNull(QuizScreenParser.findMeaning("", quiz.choices))
        assertNull(QuizScreenParser.findMeaning("분배와 구별", quiz.choices))
    }

    @Test
    fun meaningQuestionAllowsMiddleBlankMarkerForVocabularyLookup() {
        val quiz = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 1번째 문제 · 정답 0개"), entry("hold __ that"),
            entry("알맞은 뜻을 고르세요"),
            entry("1 주장하다", true), entry("2 거주하다", true),
            entry("3 물건", true), entry("4 분리하다", true),
        )))
        assertEquals("hold __ that", quiz.question)
        assertEquals(
            listOf("~라고 생각하다"),
            PhotoVocabulary.meanings(quiz.question),
        )
    }

    @Test
    fun blankQuestionRequiresUniqueStoredPhrase() {
        val quiz = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 3번째 문제 · 정답 2개"), entry("which is ___ say"),
            entry("즉, 다시 말해서"), entry("빈칸에 알맞은 말을 고르세요"),
            entry("1 as", true), entry("2 to", true), entry("3 for", true), entry("4 of", true),
        )))
        assertEquals(5, QuizScreenParser.findBlank(quiz, listOf("which is to say"))?.entryIndex)
        assertNull(QuizScreenParser.findBlank(quiz, emptyList()))
        assertNull(QuizScreenParser.findBlank(quiz, listOf("which is to say", "which is for say")))
        assertNull(QuizScreenParser.findBlank(quiz, listOf("to which is say")))
    }

    @Test
    fun blankWithIdeographicSpacesMatchesPhrase() {
        val quiz = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 7번째 문제 · 정답 4개"), entry("sensitive \u3000\u3000 ~"),
            entry("~에 민감한"), entry("빈칸에 알맞은 말을 고르세요"),
            entry("1 for", true), entry("2 to", true), entry("3 with", true), entry("4 at", true),
        )))
        assertEquals(5, QuizScreenParser.findBlank(quiz, listOf("sensitive to ~"))?.entryIndex)
    }

    @Test
    fun leadingBlankMatchesBuiltInPhraseOnlyWithMatchingHint() {
        val quiz = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 2번째 문제 · 정답 1개"), entry("\u3000\u3000value"),
            entry("가치 있는"), entry("빈칸에 알맞은 말을 고르세요"),
            entry("1 of", true), entry("2 by", true), entry("3 at", true), entry("4 on", true),
        )))
        assertEquals("___value", quiz.question)
        assertEquals(quiz.choices[0], QuizScreenParser.findBlank(quiz, emptyList()))
        assertNull(QuizScreenParser.findBlank(quiz.copy(hint = "다른 뜻"), emptyList()))
        assertNull(QuizScreenParser.findBlank(quiz, listOf("at value")))
        assertNull(QuizScreenParser.findBlank(quiz.copy(question = "value"), emptyList()))
        assertNull(QuizScreenParser.findBlank(quiz.copy(question = "___ value ___"), emptyList()))
    }

    @Test
    fun blankInSeparateEntryAndTrailingBlankArePreserved() {
        val leading = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 2번째 문제"), entry("\u3000\u3000"), entry("value"),
            entry("가치 있는"), entry("빈칸에 알맞은 말을 고르세요"),
            entry("1 of", true), entry("2 by", true), entry("3 at", true), entry("4 on", true),
        )))
        assertEquals(leading.choices[0], QuizScreenParser.findBlank(leading, emptyList()))
        val trailing = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 2번째 문제"), entry("sensitive \u3000\u3000"),
            entry("~에 민감한"), entry("빈칸에 알맞은 말을 고르세요"),
            entry("1 for", true), entry("2 to", true), entry("3 with", true), entry("4 at", true),
        )))
        assertEquals(trailing.choices[1], QuizScreenParser.findBlank(trailing, emptyList()))
    }

    @Test
    fun rejectsIncompleteQuestion() {
        assertNull(QuizScreenParser.parse(listOf(entry("알맞은 뜻을 고르세요"), entry("1 답", true))))
    }

    @Test
    fun storedMeaningsSupportAlternativesAndRejectConflicts() {
        val choices = listOf(
            QuizScreenParser.Choice("종류", 0), QuizScreenParser.Choice("가격", 1),
        )
        assertEquals(choices[0], QuizScreenParser.findStoredMeaning(listOf("정렬, 종류"), choices))
        assertNull(QuizScreenParser.findStoredMeaning(listOf("종류", "가격"), choices))
    }

    @Test
    fun reverseTranslationsMatchSynonymsOnlyWhenUnambiguous() {
        val kind = QuizScreenParser.Choice("종류", 0)
        val price = QuizScreenParser.Choice("가격", 1)
        val type = QuizScreenParser.Choice("유형", 2)
        assertEquals(kind, QuizScreenParser.findReverseMeaning("sort", listOf(kind to "kind", price to "price")))
        assertEquals(kind, QuizScreenParser.findReverseMeaning("sort", listOf(kind to "sort", type to "type")))
        assertNull(QuizScreenParser.findReverseMeaning("sort", listOf(kind to "kind", type to "type")))
        assertNull(QuizScreenParser.findReverseMeaning("sort", listOf(price to "price")))
        assertEquals(kind, QuizScreenParser.findReverseMeaning("measure", listOf(kind to "to measure")))
    }

    @Test
    fun featureMatchesCharacteristicInBothDirections() {
        val choices = listOf(
            QuizScreenParser.Choice("결함", 0), QuizScreenParser.Choice("실패", 1),
            QuizScreenParser.Choice("생물", 2), QuizScreenParser.Choice("특성", 3),
        )
        assertEquals(choices[3], QuizScreenParser.findMeaning("특징", choices))
        assertEquals(choices[3], QuizScreenParser.findReverseMeaning(
            "feature",
            listOf(
                choices[0] to "defect", choices[1] to "failure",
                choices[2] to "organism", choices[3] to "characteristic",
            ),
        ))
        assertNull(QuizScreenParser.findMeaning("특징", choices + QuizScreenParser.Choice("특색", 4)))
        assertNull(QuizScreenParser.findReverseMeaning(
            "feature",
            listOf(choices[0] to "trait", choices[3] to "characteristic"),
        ))
    }

    @Test
    fun contextualTranslationsMatchDifferentInflectionsWithoutGuessing() {
        val choices = listOf(
            QuizScreenParser.Choice("측정하다", 0), QuizScreenParser.Choice("확대하다", 1),
            QuizScreenParser.Choice("특성", 2),
        )
        assertEquals(choices[0], QuizScreenParser.findContextualMeaning(listOf("측정한 값"), choices))
        assertEquals(choices[2], QuizScreenParser.findContextualMeaning(listOf("한 가지 특징"), choices))
        assertNull(QuizScreenParser.findContextualMeaning(listOf("측정하지 않음"), choices))
        assertNull(QuizScreenParser.findContextualMeaning(listOf("측정하다", "확대한"), choices))
        assertNull(QuizScreenParser.findContextualMeaning(emptyList(), choices))
    }

    @Test
    fun consumerGoodsPhraseMatchesEquivalentKoreanChoices() {
        val quiz = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 6번째 문제 · 정답 5개"), entry("consumer goods"),
            entry("알맞은 뜻을 고르세요"),
            entry("1 공공 서비스", true), entry("2 소비자 단체", true),
            entry("3 원자재", true), entry("4 소비 상품", true),
        )))
        assertEquals("consumer goods", quiz.question)
        assertEquals(quiz.choices[3], QuizScreenParser.findMeaning("소비재", quiz.choices))
        assertEquals(quiz.choices[3], QuizScreenParser.findMeaning("소비상품", quiz.choices))
        assertNull(QuizScreenParser.findMeaning(
            "소비재", quiz.choices + QuizScreenParser.Choice("소비용품", 7),
        ))
    }

    @Test
    fun translatedMeaningSelectsOnlyUnambiguousChoice() {
        val choices = listOf(
            QuizScreenParser.Choice("증가하다", 0), QuizScreenParser.Choice("계속하다", 1),
            QuizScreenParser.Choice("멈추다", 2), QuizScreenParser.Choice("붙잡다", 3),
        )
        assertEquals(choices[2], QuizScreenParser.findMeaning("멈추다", choices))
        assertNull(QuizScreenParser.findMeaning("끝나다", choices))
        assertNull(QuizScreenParser.findMeaning("멈추다", choices + QuizScreenParser.Choice("멈추다", 4)))
    }

    @Test
    fun meaningIgnoresLeadingObjectPlaceholderAndSelectsMatchingCandidate() {
        val choices = listOf(
            QuizScreenParser.Choice("~을 보호하다", 0),
            QuizScreenParser.Choice("~을 금지하다", 1),
            QuizScreenParser.Choice("~을 억제하다", 2),
            QuizScreenParser.Choice("~을 유발하다", 3),
        )
        assertEquals(choices[3], QuizScreenParser.findStoredMeaning(PhotoVocabulary.meanings("prompt"), choices))
        assertEquals(choices[3], QuizScreenParser.findMeaning("~을/를 유발하다", choices))
        assertEquals(choices[3], QuizScreenParser.findStoredMeaning(listOf("~을/를 유발하다"), choices))
        assertEquals(choices[3], QuizScreenParser.findMeaning("유발하다", choices))
        assertEquals(choices[3], QuizScreenParser.findMeaning("~ 를 유발 하다", choices))
        val plain = QuizScreenParser.Choice("유발하다", 4)
        val alternate = QuizScreenParser.Choice("~를 유발하다", 5)
        repeat(30) {
            assertTrue(QuizScreenParser.findMeaning("~를 유발하다", choices + plain) in listOf(choices[3], plain))
            assertTrue(QuizScreenParser.findMeaning("~을 유발하다", choices + alternate) in listOf(choices[3], alternate))
            assertTrue(QuizScreenParser.findMeaning("유발하다", choices + plain) in listOf(choices[3], plain))
            assertTrue(QuizScreenParser.findStoredMeaning(
                listOf("~를 유발하다", "~을 유발하다"), choices + alternate,
            ) in listOf(choices[3], alternate))
        }
        assertNull(QuizScreenParser.findStoredMeaning(
            listOf("~를 유발하다", "~을 보호하다"), choices + alternate,
        ))
        assertNull(QuizScreenParser.findMeaning("~를 유발하다", listOf(QuizScreenParser.Choice("~에 유발하다", 0))))
        assertNull(QuizScreenParser.findMeaning("~를", choices))
        assertNull(QuizScreenParser.findMeaning("~를", listOf(QuizScreenParser.Choice("~를 유발하다", 0))))
    }

    @Test
    fun meaningQuestionAcceptsPlaceholderAndMatchesStoredMeanings() {
        val quiz = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 1번째 문제 · 정답 0개"), entry("be sensitive to ~"),
            entry("알맞은 뜻을 고르세요"),
            entry("1 ~에 민감한", true), entry("2 ~을 무시하다", true),
            entry("3 ~을 보호하다", true), entry("4 ~에 의존하다", true),
        )))
        assertEquals("be sensitive to ~", quiz.question)
        assertEquals(quiz.choices[0], QuizScreenParser.findStoredMeaning(listOf("에 민감한"), quiz.choices))
        assertEquals(
            QuizScreenParser.normalizedExpression("be sensitive to ~"),
            QuizScreenParser.normalizedExpression("be sensitive to"),
        )
        assertNull(QuizScreenParser.findMeaning(
            "민감한", listOf(QuizScreenParser.Choice("~민감한", 0), QuizScreenParser.Choice("민감한~", 1)),
        ))
    }

    @Test
    fun blankChoiceAcceptsPlaceholderButDoesNotTreatItAsBlank() {
        val quiz = requireNotNull(QuizScreenParser.parse(listOf(
            entry("연습 · 2번째 문제 · 정답 1개"), entry("sensitive ___ ~"),
            entry("~에 민감한"), entry("빈칸에 알맞은 말을 고르세요"),
            entry("1 for ~", true), entry("2 to ~", true),
            entry("3 with ~", true), entry("4 at ~", true),
        )))
        assertEquals(quiz.choices[1], QuizScreenParser.findBlank(quiz, listOf("sensitive to ~")))
        val noBlank = quiz.copy(question = "sensitive to ~")
        assertNull(QuizScreenParser.findBlank(noBlank, listOf("sensitive to ~")))
    }
}
