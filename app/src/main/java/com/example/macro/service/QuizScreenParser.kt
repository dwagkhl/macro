package com.example.macro.service

internal object QuizScreenParser {
    data class Entry(val text: String, val isButton: Boolean)
    data class Choice(val text: String, val entryIndex: Int)
    enum class Type { MEANING, BLANK }
    data class Quiz(
        val type: Type,
        val question: String,
        val hint: String,
        val progress: String,
        val choices: List<Choice>,
    )

    private val english = Regex("^[a-zA-Z]+(?:[ '\\-]+[a-zA-Z]+)*$")
    private val choicePattern = Regex("^([1-4])\\s*[.)]?\\s*(.+)$")
    private val blankMarker = Regex("[_＿]{2,}|[\\u3000]{2,}")
    private val objectPlaceholder = Regex("^\\s*~\\s*(?:을|를)(?:\\s*/\\s*(?:을|를))?\\s*")
    private val offlinePhrases = listOf(
        "of value" to "가치 있는",
        "sensitive to" to "~에 민감한",
        "be sensitive to" to "~에 민감한",
    )
    private val koreanSynonymGroups = listOf(
        setOf("특성", "특징", "특색", "특질"),
        setOf("종류", "유형", "부류"),
        setOf("결함", "흠", "결점"),
        setOf("소비재", "소비상품", "소비용품"),
    )
    private val englishSynonymGroups = listOf(
        setOf("sort", "kind", "type"),
        setOf("feature", "characteristic", "trait"),
    )

    fun parse(entries: List<Entry>): Quiz? {
        val promptIndex = entries.indexOfFirst {
            it.text.trim() == "알맞은 뜻을 고르세요" || it.text.trim() == "빈칸에 알맞은 말을 고르세요"
        }
        if (promptIndex < 1) return null
        val type = if (entries[promptIndex].text.trim() == "알맞은 뜻을 고르세요") Type.MEANING else Type.BLANK
        val progressIndex = (0 until promptIndex).lastOrNull {
            entries[it].text.contains("번째 문제")
        } ?: return null
        val questionEntries = entries.subList(progressIndex + 1, promptIndex)
        val hint = if (type == Type.BLANK) questionEntries.lastOrNull()?.text?.trim().orEmpty() else ""
        val questionParts = if (type == Type.BLANK) questionEntries.dropLast(1) else questionEntries
        val question = questionParts.joinToString(" ") {
            val text = if (type == Type.BLANK) it.text.replace(Regex("[\\u3000]{2,}"), "___") else it.text
            text.trim()
        }.trim()
        if (type == Type.MEANING && !isEnglishExpression(question)) return null
        if (type == Type.BLANK && (question.isEmpty() || hint.none { it in '가'..'힣' })) return null
        val choices = mutableListOf<Choice>()
        for (index in promptIndex + 1 until entries.size) {
            val entry = entries[index]
            if (!entry.isButton) continue
            val match = choicePattern.matchEntire(entry.text.trim()) ?: continue
            if (match.groupValues[1].toInt() != choices.size + 1) return null
            val text = match.groupValues[2].trim()
            if (type == Type.MEANING && text.none { it in '가'..'힣' }) return null
            if (type == Type.BLANK && !isEnglishExpression(text)) return null
            choices.add(Choice(text, index))
            if (choices.size == 4) break
        }
        if (choices.size != 4) return null
        return Quiz(type, question, hint, entries[progressIndex].text, choices)
    }

    private fun withoutObjectPlaceholder(text: String): String =
        objectPlaceholder.replaceFirst(text, "").replace(Regex("\\s+"), "")

    fun findMeaning(meaning: String, choices: List<Choice>): Choice? =
        findMeaningCandidates(meaning, choices).randomOrNull()

    private fun findMeaningCandidates(meaning: String, choices: List<Choice>): List<Choice> {
        val normalized = meaning.trim()
        if (normalized.isEmpty()) return emptyList()
        val meaningHasObject = objectPlaceholder.containsMatchIn(normalized)
        val meaningWithoutObject = withoutObjectPlaceholder(normalized)
        if (meaningHasObject && meaningWithoutObject.isEmpty()) return emptyList()
        if (meaningWithoutObject.isNotEmpty()) {
            val objectMatches = choices.filter {
                withoutObjectPlaceholder(it.text).equals(meaningWithoutObject, ignoreCase = true)
            }
            if (meaningHasObject || objectMatches.any { objectPlaceholder.containsMatchIn(it.text) }) {
                if (objectMatches.isNotEmpty()) return objectMatches
            }
        }
        val exact = choices.filter { it.text.equals(normalized, ignoreCase = true) }
        if (exact.size == 1) return exact
        val withoutPlaceholder = normalized.replace("~", "").trim()
        if (withoutPlaceholder.isNotEmpty()) {
            val placeholderMatches = choices.filter {
                it.text.replace("~", "").trim().equals(withoutPlaceholder, ignoreCase = true)
            }
            if (placeholderMatches.isNotEmpty()) return placeholderMatches.singleOrNull()?.let(::listOf).orEmpty()
        }
        val partial = choices.filter {
            it.text.contains(normalized, ignoreCase = true) ||
                normalized.contains(it.text, ignoreCase = true)
        }
        if (partial.isNotEmpty()) return partial.singleOrNull()?.let(::listOf).orEmpty()
        val compact = normalized.replace(Regex("\\s+"), "")
        val groups = koreanSynonymGroups.filter { compact in it }
        return choices.filter { choice ->
            val text = choice.text.replace(Regex("\\s+"), "")
            text == compact || groups.any { text in it }
        }.singleOrNull()?.let(::listOf).orEmpty()
    }

    fun findStoredMeaning(meanings: List<String>, choices: List<Choice>): Choice? {
        val matches = meanings.flatMap {
            it.replace(Regex("~\\s*(?:을\\s*/\\s*를|를\\s*/\\s*을)"), "~을")
                .split(Regex("[,;\\n/]"))
        }
            .flatMap { findMeaningCandidates(it, choices) }
            .distinct()
        if (matches.size <= 1) return matches.singleOrNull()
        val normalized = matches.map { withoutObjectPlaceholder(it.text).lowercase() }.distinct()
        return if (normalized.size == 1 && matches.any { objectPlaceholder.containsMatchIn(it.text) }) {
            matches.random()
        } else null
    }

    fun findContextualMeaning(translations: List<String>, choices: List<Choice>): Choice? {
        val tokens = translations.flatMap { Regex("[가-힣]+").findAll(it).map { match -> match.value }.toList() }
        fun baseForm(text: String): String {
            val suffix = listOf("하다", "하는", "하게", "한", "함").firstOrNull {
                text.endsWith(it) && text.length - it.length >= 2
            }
            return if (suffix == null) text else text.dropLast(suffix.length)
        }
        return choices.filter { choice ->
            val choiceTokens = Regex("[가-힣]+").findAll(choice.text).map { it.value }.toList()
            choiceTokens.size == 1 && tokens.any { token ->
                val choiceToken = choiceTokens.single()
                baseForm(token) == baseForm(choiceToken) ||
                    koreanSynonymGroups.any { token in it && choiceToken in it }
            }
        }.singleOrNull()
    }

    fun findReverseMeaning(question: String, translations: List<Pair<Choice, String>>): Choice? {
        fun normalizedEnglish(text: String): String = normalize(text).removePrefix("to ").trim()
        val target = normalizedEnglish(question)
        if (target.isEmpty()) return null
        val candidates = translations.map { (choice, translation) ->
            choice to translation.split(Regex("[,;\\n/]")).map(::normalizedEnglish)
        }
        val exact = candidates.filter { target in it.second }.map { it.first }.distinct()
        if (exact.isNotEmpty()) return exact.singleOrNull()
        val groups = englishSynonymGroups.filter { target in it }
        return candidates.filter { (_, terms) -> terms.any { term -> groups.any { term in it } } }
            .map { it.first }.distinct().singleOrNull()
    }

    fun findBlank(quiz: Quiz, words: List<String>): Choice? {
        val marker = blankMarker.find(quiz.question) ?: return null
        if (blankMarker.find(quiz.question, marker.range.last + 1) != null) return null
        val before = normalize(quiz.question.substring(0, marker.range.first))
        val after = normalize(quiz.question.substring(marker.range.last + 1))
        val hint = normalizeHint(quiz.hint)
        val phrases = words.map(::normalize).toSet() + offlinePhrases
            .filter { normalizeHint(it.second) == hint }
            .map { normalize(it.first) }
        return quiz.choices.filter { choice ->
            val candidate = listOf(before, normalize(choice.text), after)
                .filter { it.isNotEmpty() }.joinToString(" ")
            candidate in phrases
        }.singleOrNull()
    }

    private fun normalizeHint(text: String): String =
        text.replace("~", "").replace(Regex("[\\s,;]+"), "").trim()

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9'\\-]+"), " ").trim().replace(Regex("\\s+"), " ")

    fun normalizedExpression(text: String): String = normalize(text)

    private fun isEnglishExpression(text: String): Boolean {
        val withoutBlank = text.replace(Regex("[_＿]{2,}"), " ")
        if (withoutBlank.any { !it.isLetter() && !it.isWhitespace() && it !in "'-~" }) return false
        return english.matches(withoutBlank.replace("~", " ").trim().replace(Regex("\\s+"), " "))
    }
}
