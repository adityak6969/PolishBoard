package com.polishboard.ime.ime

internal data class PolishSentenceRange(
    val text: String,
    val beforeCursorLength: Int,
    val afterCursorLength: Int
)

internal fun findPolishSentenceRange(beforeCursor: String, afterCursor: String): PolishSentenceRange? {
    val text = beforeCursor + afterCursor
    val cursor = beforeCursor.length

    fun isBoundary(index: Int): Boolean {
        val character = text[index]
        if (character == '\n') return true
        if (character != '.' && character != '!' && character != '?') return false
        return index == text.lastIndex || text[index + 1].isWhitespace()
    }

    val priorBoundaries = (0 until cursor).filter(::isBoundary)
    val nextBoundary = (cursor until text.length).firstOrNull(::isBoundary)
    var start = priorBoundaries.lastOrNull()?.plus(1) ?: 0
    var end = nextBoundary?.plus(1) ?: text.length
    while (start < end && text[start].isWhitespace()) start++

    if (start >= end || text.substring(start, end).isBlank()) {
        for (boundaryIndex in priorBoundaries.indices.reversed()) {
            end = priorBoundaries[boundaryIndex] + 1
            start = priorBoundaries.getOrNull(boundaryIndex - 1)?.plus(1) ?: 0
            while (start < end && text[start].isWhitespace()) start++
            if (start < end && !text.substring(start, end).isBlank()) break
        }
    }

    if (start >= end) return null
    val candidate = text.substring(start, end)
    val firstContent = candidate.indexOfFirst { !it.isWhitespace() }
    val lastContent = candidate.indexOfLast { !it.isWhitespace() }
    if (firstContent < 0 || lastContent < firstContent) return null

    val rangeStart = start + firstContent
    val rangeEnd = start + lastContent + 1
    return PolishSentenceRange(
        text = text.substring(rangeStart, rangeEnd),
        beforeCursorLength = (cursor - rangeStart).coerceIn(0, rangeEnd - rangeStart),
        afterCursorLength = (rangeEnd - cursor).coerceIn(0, rangeEnd - rangeStart)
    )
}
