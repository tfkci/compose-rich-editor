package com.mohamedrejeb.richeditor.model

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Undo coalescing must read ONE clock for both the before-commit timestamp and the
 * after-commit note; with an injected clock far from the real monotonic time the two used
 * to be incomparable.
 */
@OptIn(ExperimentalRichTextApi::class)
class RichTextStateHistoryClockTest {

    private fun RichTextState.typeChar(ch: Char) {
        val current = annotatedString.text
        val sel = selection.min
        onTextFieldValueChange(
            TextFieldValue(current.substring(0, sel) + ch + current.substring(sel), TextRange(sel + 1))
        )
    }

    private fun stateWithClock(start: Long, set: (Long) -> Unit = {}): Pair<RichTextState, (Long) -> Unit> {
        var now = start
        val s = RichTextState(coalesceWindowMs = 500L)
        s.historyClock = { now }
        return s to { v: Long -> now = v; set(v) }
    }

    @Test
    fun quickTypingCoalescesUnderInjectedClock() {
        val (s, setNow) = stateWithClock(1_000_000_000L)
        s.typeChar('a')
        setNow(1_000_000_100L)
        s.typeChar('b')
        setNow(1_000_000_200L)
        s.typeChar('c')
        assertEquals("abc", s.annotatedString.text)
        s.history.undo()
        assertEquals("", s.annotatedString.text)
        assertFalse(s.history.canUndo)
    }

    @Test
    fun typingSeparatedByMoreThanTheWindowDoesNotCoalesceUnderInjectedClock() {
        val (s, setNow) = stateWithClock(1_000_000_000L)
        s.typeChar('a')
        setNow(1_000_000_100L)
        s.typeChar('b')
        setNow(1_000_005_000L) // far beyond the 500 ms window
        s.typeChar('c')
        assertEquals("abc", s.annotatedString.text)
        s.history.undo()
        assertEquals("ab", s.annotatedString.text)
        s.history.undo()
        assertEquals("", s.annotatedString.text)
    }
}
