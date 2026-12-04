package com.example.macro.ocr

import android.graphics.Rect
import com.example.macro.model.WordItem
import com.google.mlkit.vision.text.Text
import kotlin.math.abs

object OcrMatcher {

    private data class LineInfo(
        val text: String,
        val bounds: Rect,
        val centerY: Int,
        val isEnglish: Boolean,
        val isKorean: Boolean,
    )

    fun matchLinesToWordItems(visionText: Text, yThresholdPx: Int = 40): List<WordItem> {
        val lines = mutableListOf<LineInfo>()

        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val bounds = line.boundingBox ?: continue
                val text = line.text.trim()
                if (text.isEmpty()) continue

                val isEng = text.any { it in 'a'..'z' || it in 'A'..'Z' }
                val isKor = text.any { it in '가'..'힣' }

                lines.add(
                    LineInfo(
                        text = text,
                        bounds = bounds,
                        centerY = bounds.centerY(),
                        isEnglish = isEng,
                        isKorean = isKor,
                    ),
                )
            }
        }

        val engLines = lines.filter { it.isEnglish && !it.isKorean }.toMutableList()
        val korLines = lines.filter { it.isKorean }.toMutableList()
        val mixedLines = lines.filter { it.isEnglish && it.isKorean }.toMutableList()

        val matchedItems = mutableListOf<WordItem>()

        // 1. Line containing both English and Korean (e.g. "apple 사과")
        for (line in mixedLines) {
            val engPart = line.text.filter { it in 'a'..'z' || it in 'A'..'Z' || it == ' ' }.trim()
            val korPart = line.text.filter { it in '가'..'힣' || it == ' ' }.trim()
            if (engPart.isNotEmpty() && korPart.isNotEmpty()) {
                matchedItems.add(WordItem(engPart, korPart))
            }
        }

        // 2. Y-coordinate based matching for separate English and Korean lines
        engLines.sortBy { it.centerY }

        val usedKorIndices = mutableSetOf<Int>()

        for (eng in engLines) {
            var bestKorIndex = -1
            var minDiff = Int.MAX_VALUE

            for (i in korLines.indices) {
                if (i in usedKorIndices) continue
                val kor = korLines[i]
                val diff = abs(eng.centerY - kor.centerY)
                if (diff <= yThresholdPx && diff < minDiff) {
                    minDiff = diff
                    bestKorIndex = i
                }
            }

            if (bestKorIndex != -1) {
                usedKorIndices.add(bestKorIndex)
                matchedItems.add(WordItem(eng.text, korLines[bestKorIndex].text))
            } else {
                var fallbackIndex = -1
                var fallbackDiff = Int.MAX_VALUE
                for (i in korLines.indices) {
                    if (i in usedKorIndices) continue
                    val kor = korLines[i]
                    val diff = abs(eng.centerY - kor.centerY)
                    if (diff <= 70 && diff < fallbackDiff) {
                        fallbackDiff = diff
                        fallbackIndex = i
                    }
                }

                if (fallbackIndex != -1) {
                    usedKorIndices.add(fallbackIndex)
                    matchedItems.add(WordItem(eng.text, korLines[fallbackIndex].text))
                } else {
                    matchedItems.add(WordItem(eng.text, ""))
                }
            }
        }

        // 3. Remaining unmatched Korean lines
        for (i in korLines.indices) {
            if (i !in usedKorIndices) {
                matchedItems.add(WordItem("", korLines[i].text))
            }
        }

        return matchedItems
    }
}
