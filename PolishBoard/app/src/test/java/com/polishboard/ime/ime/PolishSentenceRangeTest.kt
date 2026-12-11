package com.polishboard.ime.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PolishSentenceRangeTest {
    @Test
    fun selectsOnlySentenceContainingCursor() {
        val before = "Earlier sentence. I am"
        val after = " available today. Another sentence."

        val range = findPolishSentenceRange(before, after)

        assertEquals("I am available today.", range?.text)
        assertEquals("I am".length, range?.beforeCursorLength)
        assertEquals(" available today.".length, range?.afterCursorLength)
    }

    @Test
    fun selectsPreviousSentenceWhenCursorFollowsSentenceAndNewline() {
        val before = "Earlier sentence.\n"

        val range = findPolishSentenceRange(before, "")

        assertEquals("Earlier sentence.", range?.text)
        assertEquals("Earlier sentence.".length, range?.beforeCursorLength)
        assertEquals(0, range?.afterCursorLength)
    }

    @Test
    fun selectsWholeTextWhenThereIsNoSentenceBoundary() {
        val range = findPolishSentenceRange("Please check", " this.")

        assertEquals("Please check this.", range?.text)
        assertEquals("Please check".length, range?.beforeCursorLength)
        assertEquals(" this.".length, range?.afterCursorLength)
    }

    @Test
    fun returnsNullForWhitespaceOnlyInput() {
        assertNull(findPolishSentenceRange("  ", "\n "))
    }
}
