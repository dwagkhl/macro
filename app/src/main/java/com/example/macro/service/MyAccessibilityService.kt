package com.example.macro.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.example.macro.MacroState
import com.example.macro.db.AppDatabase
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MyAccessibilityService : AccessibilityService() {
    private data class Screen(val quiz: QuizScreenParser.Quiz, val bounds: List<Rect>)

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val handler = Handler(Looper.getMainLooper())
    private var translator: Translator? = null
    private var reverseTranslator: Translator? = null
    private var isModelReady = false
    private var isReverseModelReady = false
    private var isProcessing = false
    private var generation = 0
    private var activeQuiz: QuizScreenParser.Quiz? = null
    private var lastSolvedQuiz: QuizScreenParser.Quiz? = null
    private var lastUnresolvedBlank: QuizScreenParser.Quiz? = null
    private var lastUnresolvedMeaning: QuizScreenParser.Quiz? = null
    private val scanTask = object : Runnable {
        override fun run() {
            if (!MacroState.isRunning) return
            processScreen()
            handler.postDelayed(this, 250)
        }
    }

    companion object {
        private const val TAG = "MacroAccessibility"
        private var instance: MyAccessibilityService? = null
        fun isConnected(): Boolean = instance != null
        fun onRunningChanged() { instance?.runningChanged() }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.KOREAN)
            .build()
        translator = Translation.getClient(options).also { client ->
            client.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener {
                    isModelReady = true
                    lastUnresolvedMeaning = null
                }
                .addOnFailureListener { Log.e(TAG, "Translation model download failed", it) }
        }
        val reverseOptions = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.KOREAN)
            .setTargetLanguage(TranslateLanguage.ENGLISH)
            .build()
        reverseTranslator = Translation.getClient(reverseOptions).also { client ->
            client.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener {
                    isReverseModelReady = true
                    lastUnresolvedMeaning = null
                }
                .addOnFailureListener {
                    Log.e(TAG, "Reverse translation model download failed", it)
                    Toast.makeText(this, "뜻 비교 모델을 다운로드하지 못했습니다.", Toast.LENGTH_SHORT).show()
                }
        }
        runningChanged()
    }

    private fun runningChanged() {
        generation++
        isProcessing = false
        activeQuiz = null
        lastSolvedQuiz = null
        lastUnresolvedBlank = null
        lastUnresolvedMeaning = null
        handler.removeCallbacks(scanTask)
        if (MacroState.isRunning) handler.post(scanTask)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event != null && MacroState.isRunning) processScreen()
    }

    private fun processScreen() {
        if (!MacroState.isRunning) return
        val screen = readScreen() ?: return
        if (isProcessing) {
            if (screen.quiz == activeQuiz) return
            generation++
            isProcessing = false
        }
        if (screen.quiz == lastSolvedQuiz || screen.quiz == lastUnresolvedBlank ||
            screen.quiz == lastUnresolvedMeaning
        ) return
        isProcessing = true
        activeQuiz = screen.quiz
        val requestGeneration = generation
        val photoChoice = if (screen.quiz.type == QuizScreenParser.Type.BLANK) {
            QuizScreenParser.findBlank(
                screen.quiz,
                PhotoVocabulary.phrasesForHint(screen.quiz.hint),
            )
        } else {
            QuizScreenParser.findStoredMeaning(
                PhotoVocabulary.meanings(screen.quiz.question),
                screen.quiz.choices,
            )
        }
        if (photoChoice != null) {
            clickChoice(screen.quiz, photoChoice, requestGeneration)
            return
        }
        serviceScope.launch {
            try {
                val db = AppDatabase.getInstance(applicationContext)
                val choice = withContext(Dispatchers.IO) {
                    if (screen.quiz.type == QuizScreenParser.Type.BLANK) {
                        val words = db.wordDao().getAllWords().map { it.english }
                        QuizScreenParser.findBlank(screen.quiz, words)
                    } else if (screen.quiz.question.contains('~')) {
                        val expression = QuizScreenParser.normalizedExpression(screen.quiz.question)
                        val meanings = db.wordDao().getAllWords()
                            .filter { QuizScreenParser.normalizedExpression(it.english) == expression }
                            .map { it.korean }
                        QuizScreenParser.findStoredMeaning(meanings, screen.quiz.choices)
                    } else {
                        val meanings = db.wordDao().searchKoreanMeanings(screen.quiz.question)
                        QuizScreenParser.findStoredMeaning(meanings, screen.quiz.choices)
                    }
                }
                if (!isCurrent(requestGeneration)) return@launch
                if (choice != null) {
                    clickChoice(screen.quiz, choice, requestGeneration)
                } else if (screen.quiz.type == QuizScreenParser.Type.MEANING) {
                    translateMeaning(screen.quiz, requestGeneration)
                } else {
                    askQuizApi(screen.quiz, requestGeneration)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not process quiz screen", e)
                if (isCurrent(requestGeneration)) isProcessing = false
            }
        }
    }

    private fun isCurrent(requestGeneration: Int): Boolean =
        MacroState.isRunning && requestGeneration == generation

    private fun translateMeaning(quiz: QuizScreenParser.Quiz, requestGeneration: Int) {
        serviceScope.launch {
            val results = Channel<Pair<Boolean, String?>>(Channel.UNLIMITED)
            val online = launch {
                val result = try {
                    val text = quiz.question.replace("~", " ").trim()
                    withContext(Dispatchers.IO) { OnlineTranslationClient.translate(text) }.also {
                        Log.i(TAG, "Online translation received")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Online translation failed", e)
                    null
                }
                results.send(false to result)
            }
            val client = translator.takeIf { isModelReady }
            val offline = if (client != null) launch {
                val result = try {
                    suspendCancellableCoroutine<String> { continuation ->
                        client.translate(quiz.question)
                            .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                            .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Offline translation failed", e)
                    null
                }
                results.send(true to result)
            } else null
            var offlineAvailable = false
            try {
                repeat(if (offline == null) 1 else 2) {
                    val (isOffline, translated) = results.receive()
                    if (!isCurrent(requestGeneration)) return@launch
                    if (readScreen()?.quiz != quiz) {
                        isProcessing = false
                        return@launch
                    }
                    if (translated != null) {
                        if (isOffline) offlineAvailable = true
                        val choice = QuizScreenParser.findMeaning(translated, quiz.choices)
                        if (choice != null) {
                            Log.i(TAG, if (isOffline) "Offline translation matched" else "Online translation matched")
                            clickChoice(quiz, choice, requestGeneration)
                            return@launch
                        }
                    }
                }
                lookupDictionary(quiz, requestGeneration, offlineAvailable)
            } finally {
                online.cancel()
                offline?.cancel()
                results.close()
            }
        }
    }

    private fun lookupDictionary(quiz: QuizScreenParser.Quiz, requestGeneration: Int, useContext: Boolean) {
        serviceScope.launch {
            var choice: QuizScreenParser.Choice? = null
            if (QuizApiClient.dictionaryAvailable && !quiz.question.contains('~')) {
                try {
                    val meanings = withContext(Dispatchers.IO) { QuizApiClient.dictionaryMeanings(quiz) }
                    choice = QuizScreenParser.findStoredMeaning(meanings, quiz.choices)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Dictionary lookup failed; continuing with other sources", e)
                }
            }
            if (!isCurrent(requestGeneration)) return@launch
            if (readScreen()?.quiz != quiz) {
                isProcessing = false
            } else if (choice != null) {
                clickChoice(quiz, choice, requestGeneration)
            } else if (useContext) {
                compareContextualTranslations(quiz, requestGeneration)
            } else {
                compareReverseTranslations(quiz, requestGeneration)
            }
        }
    }

    private fun compareContextualTranslations(quiz: QuizScreenParser.Quiz, requestGeneration: Int) {
        val client = translator
        if (client == null || !quiz.question.matches(Regex("^[a-zA-Z]+$"))) {
            compareReverseTranslations(quiz, requestGeneration)
            return
        }
        val contexts = listOf("a ${quiz.question}", "to ${quiz.question}")
        translateAll(client, contexts, quiz, requestGeneration,
            onSuccess = { translations ->
                val result = QuizScreenParser.findContextualMeaning(translations, quiz.choices)
                if (result != null) clickChoice(quiz, result, requestGeneration)
                else compareReverseTranslations(quiz, requestGeneration)
            },
            onFailure = { compareReverseTranslations(quiz, requestGeneration) },
        )
    }

    private fun compareReverseTranslations(quiz: QuizScreenParser.Quiz, requestGeneration: Int) {
        val client = reverseTranslator
        if (!isReverseModelReady || client == null) {
            askQuizApi(quiz, requestGeneration)
            return
        }
        translateAll(client, quiz.choices.map { it.text }, quiz, requestGeneration,
            onSuccess = { results ->
                val translations = quiz.choices.zip(results)
                val choice = QuizScreenParser.findReverseMeaning(quiz.question, translations)
                if (choice != null) {
                    clickChoice(quiz, choice, requestGeneration)
                } else {
                    askQuizApi(quiz, requestGeneration)
                }
            },
            onFailure = { askQuizApi(quiz, requestGeneration) },
        )
    }

    private fun translateAll(
        client: Translator,
        texts: List<String>,
        quiz: QuizScreenParser.Quiz,
        requestGeneration: Int,
        onSuccess: (List<String>) -> Unit,
        onFailure: () -> Unit,
    ) {
        val results = arrayOfNulls<String>(texts.size)
        var remaining = texts.size
        var finished = false
        texts.forEachIndexed { index, text ->
            client.translate(text)
                .addOnSuccessListener { translated ->
                    if (!finished && isCurrent(requestGeneration)) {
                        results[index] = translated
                        remaining--
                        if (remaining == 0) {
                            finished = true
                            if (readScreen()?.quiz == quiz) onSuccess(results.filterNotNull())
                            else isProcessing = false
                        }
                    }
                }
                .addOnFailureListener { error ->
                    if (!finished && isCurrent(requestGeneration)) {
                        finished = true
                        Log.e(TAG, "Batch translation failed", error)
                        if (readScreen()?.quiz == quiz) onFailure()
                        else isProcessing = false
                    }
                }
        }
    }

    private fun askQuizApi(quiz: QuizScreenParser.Quiz, requestGeneration: Int) {
        serviceScope.launch {
            try {
                val choice = withContext(Dispatchers.IO) { QuizApiClient.answer(quiz) }
                if (!isCurrent(requestGeneration)) return@launch
                if (choice != null) {
                    clickChoice(quiz, choice, requestGeneration)
                } else {
                    markUnresolved(quiz, "AI가 답을 확신하지 못했습니다. 직접 선택해주세요.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz relay failed", e)
                if (isCurrent(requestGeneration)) {
                    markUnresolved(quiz, "AI 중계 서버에 연결하지 못했습니다. 직접 선택해주세요.")
                }
            }
        }
    }

    private fun markUnresolved(quiz: QuizScreenParser.Quiz, message: String) {
        if (quiz.type == QuizScreenParser.Type.BLANK) lastUnresolvedBlank = quiz
        else lastUnresolvedMeaning = quiz
        isProcessing = false
        if (readScreen()?.quiz == quiz) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun clickChoice(quiz: QuizScreenParser.Quiz, choice: QuizScreenParser.Choice, requestGeneration: Int) {
        if (!isCurrent(requestGeneration)) return
        val current = readScreen()
        if (current?.quiz == quiz) {
            val rect = current.bounds[choice.entryIndex]
            if (!rect.isEmpty) {
                val path = Path().apply { moveTo(rect.centerX().toFloat(), rect.centerY().toFloat()) }
                val gesture = GestureDescription.Builder()
                    .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
                    .build()
                if (dispatchGesture(gesture, null, null)) lastSolvedQuiz = quiz
                else Log.w(TAG, "Could not dispatch quiz answer gesture")
            }
        }
        isProcessing = false
    }

    private fun readScreen(): Screen? {
        val root = rootInActiveWindow ?: return null
        val entries = mutableListOf<QuizScreenParser.Entry>()
        val bounds = mutableListOf<Rect>()
        collectWebEntries(root, false, entries, bounds)
        val quiz = QuizScreenParser.parse(entries) ?: return null
        return Screen(quiz, bounds)
    }

    private fun collectWebEntries(
        node: AccessibilityNodeInfo,
        insideWebView: Boolean,
        entries: MutableList<QuizScreenParser.Entry>,
        bounds: MutableList<Rect>,
    ) {
        val inWebView = insideWebView || node.className?.toString() == "android.webkit.WebView"
        if (inWebView && node.isVisibleToUser) {
            val rawText = node.text?.toString().orEmpty()
            val text = if (rawText.contains(Regex("[\\u3000]{2,}"))) rawText else rawText.trim()
            if (text.isNotEmpty()) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                entries.add(QuizScreenParser.Entry(text, node.className?.toString() == "android.widget.Button"))
                bounds.add(rect)
            }
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collectWebEntries(it, inWebView, entries, bounds) }
        }
    }

    override fun onInterrupt() {
        handler.removeCallbacks(scanTask)
        generation++
        isProcessing = false
        activeQuiz = null
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        handler.removeCallbacks(scanTask)
        generation++
        serviceScope.cancel()
        translator?.close()
        reverseTranslator?.close()
        super.onDestroy()
    }
}
