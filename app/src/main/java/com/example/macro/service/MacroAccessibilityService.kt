package com.example.macro.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.macro.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MacroAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var lastClickTime = 0L
    private val clickCooldownMs = 1200L
    private var isProcessing = false

    private data class NodeInfoData(
        val text: String,
        val bounds: Rect,
        val node: AccessibilityNodeInfo,
    )

    companion object {
        var isServiceEnabled = false
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceEnabled = true
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceEnabled = false
        serviceScope.cancel()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val eventType = event.eventType
        if ((eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) ||
            (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        ) {
            val now = SystemClock.uptimeMillis()
            if (now - lastClickTime < clickCooldownMs || isProcessing) {
                return
            }

            processScreenContent()
        }
    }

    override fun onInterrupt() {
        // Intentionally empty
    }

    private fun processScreenContent() {
        val rootNode = rootInActiveWindow ?: return
        isProcessing = true

        serviceScope.launch {
            try {
                val nodeDataList = mutableListOf<NodeInfoData>()
                collectNodes(rootNode, nodeDataList)

                if (nodeDataList.isEmpty()) {
                    isProcessing = false
                    return@launch
                }

                val db = AppDatabase.getInstance(applicationContext)
                val allWords = db.wordDao().getAllWords()

                if (allWords.isEmpty()) {
                    isProcessing = false
                    return@launch
                }

                val wordMap = allWords.associateBy(
                    keySelector = { it.english.lowercase().trim() },
                    valueTransform = { it.korean.trim() },
                )

                var targetKoreanMeaning: String? = null

                for (info in nodeDataList) {
                    val cleanText = info.text.lowercase().trim()
                    if (wordMap.containsKey(cleanText)) {
                        targetKoreanMeaning = wordMap[cleanText]
                        break
                    }
                }

                if (!targetKoreanMeaning.isNullOrEmpty()) {
                    for (info in nodeDataList) {
                        val screenText = info.text.trim()
                        if (screenText.contains(targetKoreanMeaning) || targetKoreanMeaning.contains(screenText)) {
                            if (info.bounds.width() > 0 && info.bounds.height() > 0) {
                                val clickX = info.bounds.centerX().toFloat()
                                val clickY = info.bounds.centerY().toFloat()

                                withContext(Dispatchers.Main) {
                                    dispatchTapGesture(clickX, clickY)
                                }

                                lastClickTime = SystemClock.uptimeMillis()
                                break
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Ignore transient node traversal exceptions
            } finally {
                isProcessing = false
            }
        }
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, list: MutableList<NodeInfoData>) {
        if (node == null) return

        val text = node.text?.toString()?.trim() ?: node.contentDescription?.toString()?.trim()
        if (!text.isNullOrEmpty()) {
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            list.add(NodeInfoData(text, bounds, node))
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            collectNodes(child, list)
        }
    }

    private fun dispatchTapGesture(x: Float, y: Float) {
        val path = Path().apply {
            moveTo(x, y)
        }

        val stroke = GestureDescription.StrokeDescription(path, 0, 50)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        dispatchGesture(gesture, null, null)
    }
}
